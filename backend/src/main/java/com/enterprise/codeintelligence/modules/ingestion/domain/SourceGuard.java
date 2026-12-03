package com.enterprise.codeintelligence.modules.ingestion.domain;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class SourceGuard {
    public static final int MAX_BYTES=20*1024*1024;
    private static final int MAX_EXPANDED=100*1024*1024;
    private static final int MAX_ENTRIES=2000;
    private SourceGuard() {}

    public static int checkFile(String filename,byte[] contents) {
        checkName(filename);
        checkBytes(contents);
        for(byte value:contents) if(value==0) throw bad("Binary data is not accepted");
        return 1;
    }

    public static int checkFile(String filename,Path content) {
        checkName(filename);
        byte[] buffer=new byte[8192];
        try(InputStream in=Files.newInputStream(content)) {
            int n;long total=0;
            while((n=in.read(buffer))!=-1) {
                total+=n;
                if(total>MAX_BYTES) throw bad("Source exceeds 20 MiB");
                for(int i=0;i<n;i++) if(buffer[i]==0) throw bad("Binary data is not accepted");
            }
            if(total==0) throw bad("Source must not be empty");
        } catch(IOException failure) {
            throw bad("Cannot inspect source file");
        }
        return 1;
    }

    public static int checkSnippet(String name,String snippet) {
        checkName(name);
        if(snippet==null||snippet.isBlank()) throw bad("Nonempty snippet required");
        return checkFile(name,snippet.getBytes(StandardCharsets.UTF_8));
    }

    public static int checkZip(byte[] archive) {
        checkBytes(archive);
        try {
            Path temp=Files.createTempFile("source-guard-", ".zip");
            try {
                Files.write(temp,archive);
                return checkZip(temp);
            } finally {Files.deleteIfExists(temp);}
        } catch(IOException failure) {
            throw bad("Cannot inspect ZIP archive");
        }
    }

    public static int checkZip(Path archive) {
        try(InputStream header=Files.newInputStream(archive)) {
            if(header.read()!='P'||header.read()!='K'||header.read()!=3||header.read()!=4)
                throw bad("ZIP signature required");
        } catch(IOException failure) {
            throw bad("Cannot inspect ZIP archive");
        }
        Set<String> paths=new HashSet<>();
        int entries=0;long expanded=0;
        byte[] buffer=new byte[8192];
        try(ZipInputStream zip=new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                String path=entry.getName();
                checkPath(path);
                if(!paths.add(path.toLowerCase(Locale.ROOT))) throw bad("Duplicate ZIP path");
                if(++entries>MAX_ENTRIES) throw bad("Too many ZIP entries");
                int n;
                while((n=zip.read(buffer))!=-1) {
                    expanded+=n;
                    if(expanded>MAX_EXPANDED) throw bad("ZIP expansion limit exceeded");
                }
                zip.closeEntry();
            }
        } catch(IOException failure) {
            throw bad("Invalid or encrypted ZIP archive");
        }
        if(entries==0) throw bad("ZIP must have entries");
        return entries;
    }

    private static void checkBytes(byte[] value) {
        if(value==null||value.length==0||value.length>MAX_BYTES)
            throw bad("Source must contain 1 to 20971520 bytes");
    }
    public static void checkUploadName(String name) {checkName(name);}

    private static void checkName(String name) {
        if(name==null||name.isBlank()||name.length()>180) throw bad("Invalid file name");
        checkPath(name);
        if(name.contains("/")) throw bad("Expected one file, not a path");
    }
    private static void checkPath(String path) {
        if(path==null||path.isBlank()||path.length()>250||path.startsWith("/")
           ||path.indexOf('\\')>=0||path.indexOf(':')>=0||path.indexOf(0)>=0)
            throw bad("Unsafe archive path");
        for(String part:path.split("/")) {
            if(part.equals("..")||part.equals(".")||part.equalsIgnoreCase(".git"))
                throw bad("Unsafe archive path component");
        }
        if(path.startsWith("//")) throw bad("Unsafe archive root");
    }
    public static final class InvalidSourceException extends ResponseStatusException {
        public InvalidSourceException(String reason) {super(HttpStatus.BAD_REQUEST,reason);}
    }
    private static InvalidSourceException bad(String message) {
        return new InvalidSourceException(message);
    }
}
