package com.enterprise.codeintelligence.modules.explorer.domain;

import com.enterprise.codeintelligence.modules.explorer.domain.SourceLexicalParser.Reference;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Inspects untrusted bytes in memory-bounded streams; never extracts or executes. */
public final class SourceIndexBuilder {
    private static final int PREVIEW_BYTES=128*1024;
    private static final int MAX_FILES=2000;
    private static final int MAX_TOTAL_REFERENCES=10000;
    private static final long MAX_EXPANDED=100L*1024*1024;
    private SourceIndexBuilder() {}
    public record FileRecord(String path,String language,int bytes,int lines,int symbols,
                             boolean truncated,List<Reference> dependencies) {}
    public record Result(List<FileRecord> files,int lineCount,int dependencyCount) {}

    public static Result build(String kind,String filename,InputStream input) throws IOException {
        List<FileRecord> files=new ArrayList<>();
        if("ZIP".equals(kind)||"GITHUB".equals(kind)) {
            try(ZipInputStream zip=new ZipInputStream(input)) {
                ZipEntry entry;long expanded=0;int totalReferences=0;
                while((entry=zip.getNextEntry())!=null) {
                    String path=entry.getName();
                    checkPath(path);
                    if(entry.isDirectory()) {zip.closeEntry();continue;}
                    if(files.size()>=MAX_FILES) throw invalid("Too many source files");
                    ReadResult read=read(zip,MAX_EXPANDED-expanded);
                    expanded+=read.bytes();
                    FileRecord file=limited(convert(path,read),
                        MAX_TOTAL_REFERENCES-totalReferences);
                    totalReferences+=file.dependencies().size();
                    files.add(file);
                    zip.closeEntry();
                }
            }
        } else {
            checkPath(filename);
            files.add(convert(filename,read(input,20L*1024*1024)));
        }
        if(files.isEmpty()) throw invalid("No source files found");
        int lines=files.stream().mapToInt(FileRecord::lines).sum();
        int imports=files.stream().mapToInt(f->f.dependencies().size()).sum();
        return new Result(List.copyOf(files),lines,imports);
    }

    private record ReadResult(byte[] preview,int bytes,int lines,boolean truncated,boolean binary) {}
    private static ReadResult read(InputStream input,long budget) throws IOException {
        byte[] chunk=new byte[8192];int count=0,breaks=0,last=-1;
        boolean binary=false;var preview=new ByteArrayOutputStream();
        int n;
        while((n=input.read(chunk))!=-1) {
            if(count+(long)n>budget || count+(long)n>MAX_EXPANDED)
                throw invalid("Source expansion exceeds configured limit");
            count+=n;
            for(int i=0;i<n;i++) {
                if(chunk[i]==0) binary=true;
                if(chunk[i]==10) breaks++;
            }
            last=chunk[n-1]&0xff;
            if(preview.size()<PREVIEW_BYTES) {
                int len=Math.min(n,PREVIEW_BYTES-preview.size());
                preview.write(chunk,0,len);
            }
        }
        return new ReadResult(preview.toByteArray(),count,
            count==0?0:breaks+(last==10?0:1),count>PREVIEW_BYTES,binary);
    }

    private static FileRecord convert(String path,ReadResult read) {
        String language=read.binary()?"Binary":SourceLanguageCatalog.detect(path);
        String preview=read.binary()?"":new String(read.preview(),StandardCharsets.UTF_8);
        var parsed=SourceLexicalParser.parse(path,language,preview);
        return new FileRecord(path,language,read.bytes(),read.lines(),parsed.symbols(),
            read.truncated(),parsed.references());
    }

    private static FileRecord limited(FileRecord file,int remaining) {
        if(file.dependencies().size()<=remaining) return file;
        return new FileRecord(file.path(),file.language(),file.bytes(),file.lines(),
            file.symbols(),file.truncated(),
            List.copyOf(file.dependencies().subList(0,Math.max(0,remaining))));
    }

    private static void checkPath(String name) {
        if(name==null||name.isBlank()||name.length()>250||name.startsWith("/")
           ||name.indexOf('\\')>=0||name.indexOf(':')>=0||name.indexOf(0)>=0)
            throw invalid("Unsafe source path");
        for(String segment:name.split("/")) {
            if(segment.equals("..")||segment.equals(".")||
               segment.equalsIgnoreCase(".git"))
                throw invalid("Unsafe source path");
        }
    }
    private static ResponseStatusException invalid(String reason) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST,reason);
    }
}
