package com.enterprise.codeintelligence.modules.ingestion.infrastructure;

import com.enterprise.codeintelligence.modules.ingestion.domain.SourceGuard;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** Development-only quarantine; no raw download API. Use object storage before production. */
@Component
@Profile("rbac")
public class LocalQuarantineStore {
    private final Path root;

    public LocalQuarantineStore(@Value("${app.ingestion.quarantine-root:.local/source-quarantine}")
                                String location) throws IOException {
        root=Path.of(location).toAbsolutePath().normalize();
        Files.createDirectories(root);
        if(Files.isSymbolicLink(root)||!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Quarantine root must be a real directory");
    }

    public record Staged(Path file,int byteCount,String sha256) {}

    public Staged stage(InputStream input) throws IOException {
        Path temp=Files.createTempFile(root,"stage-", ".part");
        boolean complete=false;
        try(OutputStream output=Files.newOutputStream(temp)) {
            MessageDigest digest;
            try {digest=MessageDigest.getInstance("SHA-256");}
            catch(NoSuchAlgorithmException error) {throw new IllegalStateException(error);}
            byte[] chunk=new byte[8192];int n;int count=0;
            while((n=input.read(chunk))!=-1) {
                count+=n;
                if(count>SourceGuard.MAX_BYTES)
                    throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE,
                        "Source exceeds 20 MiB");
                digest.update(chunk,0,n);
                output.write(chunk,0,n);
            }
            if(count==0) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Empty source");
            complete=true;
            return new Staged(temp,count,HexFormat.of().formatHex(digest.digest()));
        } finally {
            if(!complete) Files.deleteIfExists(temp);
        }
    }

    public String promote(Staged staged,UUID id) throws IOException {
        String name=id.toString()+".snapshot";
        Path target=root.resolve(name);
        Files.move(staged.file(),target,StandardCopyOption.ATOMIC_MOVE);
        return name;
    }

    public void discard(Staged staged) {
        try {Files.deleteIfExists(staged.file());}
        catch(IOException ignored) { /* caller may schedule local orphan cleanup */ }
    }

    /** Read-only access to server-generated keys; never accept client paths. */
    public InputStream open(String key) throws IOException {
        if(key==null||!key.matches("[0-9a-f-]{36}\\.snapshot"))
            throw new IOException("Invalid quarantine key");
        Path file=root.resolve(key);
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Quarantine object missing or unsafe");
        return Files.newInputStream(file);
    }

    public void remove(String key) {
        if(key==null||!key.matches("[0-9a-f-]{36}\\.snapshot"))
            throw new IllegalArgumentException("Not a quarantine key");
        try {Files.deleteIfExists(root.resolve(key));}
        catch(IOException failure) {throw new IllegalStateException("Cannot remove quarantine object",failure);}
    }
}
