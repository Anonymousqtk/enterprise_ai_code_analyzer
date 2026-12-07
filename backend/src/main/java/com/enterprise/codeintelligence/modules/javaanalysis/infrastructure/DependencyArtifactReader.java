package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import com.enterprise.codeintelligence.modules.explorer.infrastructure.SourceIndexRepository;
import com.enterprise.codeintelligence.modules.ingestion.infrastructure.LocalQuarantineStore;
import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.zip.*;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Stages dependency evidence only, never extracts or executes source code. */
@Component
@Profile("rbac")
public class DependencyArtifactReader {
    private static final long MAX_EXPANDED=80L*1024*1024;
    private final SourceIndexRepository indexes;
    private final LocalQuarantineStore quarantine;
    public DependencyArtifactReader(SourceIndexRepository indexes,LocalQuarantineStore quarantine){
        this.indexes=indexes;this.quarantine=quarantine;
    }
    public record Staged(int artifacts,long bytes,int manifests){}
    public Staged stage(UUID org,UUID project,UUID snapshot,Path destination)throws IOException{
        var payload=indexes.payload(org,project,snapshot);
        var index=indexes.view(org,project,snapshot);
        if(payload==null||index==null)throw new IOException("INDEXED_SNAPSHOT_REQUIRED");
        byte[] bytes;
        try(InputStream in=payload.storageKey()!=null?quarantine.open(payload.storageKey())
                :new ByteArrayInputStream(payload.legacy()==null?new byte[0]:payload.legacy())){
            bytes=in.readNBytes(SourceGuard.MAX_BYTES+1);
        }
        if(bytes.length>SourceGuard.MAX_BYTES||!sha(bytes).equals(payload.sha256())
            ||!index.sha256().equals(payload.sha256()))
            throw new IOException("SNAPSHOT_HASH_MISMATCH");
        Files.createDirectories(destination);
        if("ZIP".equals(payload.kind())||"GITHUB".equals(payload.kind()))
            return fromZip(bytes,destination);
        if(isManifest(payload.name())){
            Files.write(destination.resolve(Path.of(payload.name()).getFileName().toString()),bytes,
                StandardOpenOption.CREATE_NEW);
            return new Staged(0,bytes.length,1);
        }
        if(!isBinary(payload.name()))return new Staged(0,0,0);
        String filename=Path.of(payload.name()).getFileName().toString();
        Files.write(destination.resolve(filename),bytes,StandardOpenOption.CREATE_NEW);
        return new Staged(1,bytes.length,0);
    }
    static Staged fromZip(byte[] data,Path dest)throws IOException{
        int entries=0,count=0,manifests=0;long sum=0;
        Set<String> accepted=new HashSet<>();
        byte[] buffer=new byte[8192];
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(data))){
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null){
                if(++entries>2000)throw new IOException("ZIP_ENTRY_LIMIT");
                String name=entry.getName();
                if(name==null||name.startsWith("/")||name.contains("\\")
                    ||name.contains(":")||name.length()>250
                    ||Arrays.stream(name.split("/")).anyMatch(part->part.equals("..")
                        ||part.equals(".")||part.equalsIgnoreCase(".git")))
                    throw new IOException("UNSAFE_ARCHIVE_PATH");
                if(entry.isDirectory()){zip.closeEntry();continue;}
                boolean selected=isBinary(name);
                if(isManifest(name))manifests++;
                Path file=dest.resolve(name).normalize();
                if(selected&&(!file.startsWith(dest)||!accepted.add(name)))
                    throw new IOException("DUPLICATE_OR_UNSAFE_ARTIFACT");
                if(selected||isManifest(name))Files.createDirectories(file.getParent());
                try(OutputStream out=(selected||isManifest(name))?Files.newOutputStream(file,StandardOpenOption.CREATE_NEW)
                    :OutputStream.nullOutputStream()){
                    int n;while((n=zip.read(buffer))!=-1){
                        sum+=n;
                        if(sum>MAX_EXPANDED)throw new IOException("ZIP_EXPANSION_LIMIT");
                        if(selected||isManifest(name))out.write(buffer,0,n);
                    }
                }
                if(selected)count++;
                zip.closeEntry();
            }
        }
        return new Staged(count,sum,manifests);
    }
    static boolean isManifest(String name){
        if(name==null||name.isBlank())return false;
        String base=name.substring(name.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
        return base.equals("pom.xml")||base.equals("gradle.lockfile")
            ||base.equals("build.gradle")||base.equals("build.gradle.kts");
    }
    static boolean isBinary(String name){
        if(name==null||name.isBlank())return false;
        String base=name.substring(name.lastIndexOf('/')+1).toLowerCase(Locale.ROOT);
        return base.endsWith(".jar")||base.endsWith(".war")||base.endsWith(".ear");
    }
    static boolean eligible(String name){return isManifest(name)||isBinary(name);}
    private static String sha(byte[] bytes)throws IOException{
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));}
        catch(NoSuchAlgorithmException e){throw new IOException(e);}
    }
}
