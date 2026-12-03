package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.LocalQuarantineStore;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Bounded untrusted Java file reader. Never extracts, compiles, loads classes or runs code. */
@Component
@Profile("rbac")
public class JavaSourceReader {
    private static final int MAX_BYTES=128*1024;
    private static final long MAX_UNCOMPRESSED=100L*1024*1024;
    private final SourceIndexRepository indexes;
    private final LocalQuarantineStore quarantine;
    public record JavaFile(String path,String content) {}
    public record ReadResult(List<JavaFile> files,List<SkippedFile> skippedFiles,int discovered) {}
    public record SkippedFile(String path,String status) {}

    public JavaSourceReader(SourceIndexRepository indexes,LocalQuarantineStore quarantine){
        this.indexes=indexes;this.quarantine=quarantine;
    }
    public ReadResult read(UUID org,UUID project,UUID snapshot) throws IOException {
        var payload=indexes.payload(org,project,snapshot);
        var index=indexes.view(org,project,snapshot);
        if(payload==null||index==null)throw new ResponseStatusException(HttpStatus.NOT_FOUND,
            "Authorized indexed snapshot required");
        byte[] bytes;
        try(InputStream input=open(payload)){
            bytes=input.readNBytes(SourceGuard.MAX_BYTES+1);
        }
        if(bytes.length>SourceGuard.MAX_BYTES)throw rejected("Snapshot exceeds 20 MiB");
        if(!hash(bytes).equals(payload.sha256())||!index.sha256().equals(payload.sha256()))
            throw rejected("Snapshot hash mismatch");
        Set<String> javaPaths=new HashSet<>();
        index.files().forEach(file->{if("Java".equalsIgnoreCase(file.language())
            ||("JAVA".equalsIgnoreCase(file.language())))javaPaths.add(file.path());});
        if("ZIP".equals(payload.kind())||"GITHUB".equals(payload.kind()))
            return zip(bytes,javaPaths);
        String name=payload.name();
        if(!javaPaths.contains(name))return new ReadResult(List.of(),List.of(),0);
        if(bytes.length>MAX_BYTES||containsNul(bytes))return new ReadResult(List.of(),
            List.of(new SkippedFile(name,bytes.length>MAX_BYTES
                ?"SKIPPED_TOO_LARGE":"SKIPPED_BINARY")),1);
        try{
            return new ReadResult(List.of(new JavaFile(name,decode(bytes))),List.of(),1);
        }catch(CharacterCodingException malformed){
            return new ReadResult(List.of(),List.of(new SkippedFile(name,"SKIPPED_ENCODING")),1);
        }
    }
    private ReadResult zip(byte[] bytes,Set<String> indexed) throws IOException {
        List<JavaFile> accepted=new ArrayList<>();
        int found=0,entries=0;
        Set<String> seen=new HashSet<>();
        List<SkippedFile> rejectedFiles=new ArrayList<>();
        long expanded=0;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes))){
            ZipEntry entry;
            byte[] chunk=new byte[8192];
            while((entry=zip.getNextEntry())!=null){
                if(++entries>2000)throw rejected("Too many ZIP entries");
                String name=entry.getName();
                if(!safe(name))throw rejected("Unsafe ZIP entry");
                if(entry.isDirectory()){zip.closeEntry();continue;}
                boolean java=indexed.contains(name);
                if(java){
                    if(!seen.add(name))throw rejected("Duplicate indexed Java file in ZIP");
                    found++;
                }
                ByteArrayOutputStream preview=new ByteArrayOutputStream();
                int n;boolean binary=false;int count=0;
                while((n=zip.read(chunk))!=-1){
                    expanded+=n;count+=n;
                    if(expanded>MAX_UNCOMPRESSED)throw rejected("ZIP expansion limit exceeded");
                    if(java&&count<=MAX_BYTES){
                        for(int i=0;i<n;i++)if(chunk[i]==0)binary=true;
                        preview.write(chunk,0,n);
                    }
                }
                if(java){
                    if(count>MAX_BYTES||binary){rejectedFiles.add(new SkippedFile(name,
                        count>MAX_BYTES?"SKIPPED_TOO_LARGE":"SKIPPED_BINARY"));}
                    else{
                        try{accepted.add(new JavaFile(name,decode(preview.toByteArray())));}
                        catch(CharacterCodingException malformed){
                            rejectedFiles.add(new SkippedFile(name,"SKIPPED_ENCODING"));
                        }
                    }
                }
                zip.closeEntry();
            }
        }
        if(found!=indexed.size())throw rejected("Indexed Java file manifest mismatch");
        return new ReadResult(List.copyOf(accepted),List.copyOf(rejectedFiles),found);
    }
    private InputStream open(SourceIndexRepository.Payload payload) throws IOException {
        return payload.storageKey()!=null?quarantine.open(payload.storageKey())
            :new ByteArrayInputStream(payload.legacy()==null?new byte[0]:payload.legacy());
    }
    private static String decode(byte[] bytes) throws CharacterCodingException{
        return StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString();
    }
    private static boolean safe(String name){
        if(name==null||name.isBlank()||name.length()>250||name.startsWith("/")
            ||name.indexOf('\\')>=0||name.indexOf(':')>=0||name.indexOf(0)>=0)return false;
        for(String segment:name.split("/"))if(segment.equals("..")||segment.equals(".")
            ||segment.equalsIgnoreCase(".git"))return false;
        return true;
    }
    private static boolean containsNul(byte[] data){
        for(byte b:data)if(b==0)return true;
        return false;
    }
    private static String hash(byte[] bytes){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new IllegalStateException(e);}
    }
    private static ResponseStatusException rejected(String why){
        return new ResponseStatusException(HttpStatus.CONFLICT,why);
    }
}
