package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Opt-in offline Maven resolution in a resource-limited container, never on the host. */
final class OfflineMavenDependencyResolver {
    record Result(int artifacts, String reason) {}
    private OfflineMavenDependencyResolver() {}

    /** Choose a unique shallowest POM; ambiguity must not silently scan one module. */
    static Path findPom(Path scan) throws IOException {
        try (var paths = Files.walk(scan, 12)) {
            var poms = paths.filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().equals("pom.xml"))
                .sorted(Comparator.comparingInt((Path p) -> scan.relativize(p).getNameCount())
                    .thenComparing(Path::toString)).toList();
            if (poms.isEmpty()) return null;
            int depth = scan.relativize(poms.get(0)).getNameCount();
            if (poms.size() > 1 && scan.relativize(poms.get(1)).getNameCount() == depth)
                return null;
            return poms.get(0);
        }
    }

    static Result resolve(Path scan, Path output, String image, String cache) throws IOException {
        Path pom = findPom(scan);
        if (pom == null) return new Result(0, "MAVEN_ROOT_POM_REQUIRED");
        if (image == null || !image.matches("^(docker\\.io/)?(library/)?maven@sha256:[a-f0-9]{64}$")) {
            return new Result(0, "MAVEN_RESOLVER_IMAGE_DIGEST_REQUIRED");
        }
        if (cache == null || cache.isBlank()) {
            return new Result(0, "MAVEN_OFFLINE_CACHE_REQUIRED");
        }
        Path repository = Path.of(cache).toAbsolutePath().normalize();
        if (!Files.isDirectory(repository) || Files.isSymbolicLink(repository)) {
            return new Result(0, "MAVEN_OFFLINE_CACHE_REQUIRED");
        }
        String container = "p10-maven-" + UUID.randomUUID().toString().replace("-", "");
        List<String> command = List.of(
            "docker", "run", "--rm", "--name", container, "--pull=never", "--network=none",
            "--read-only", "--cap-drop=ALL", "--security-opt=no-new-privileges",
            "--pids-limit=128", "--memory=2048m", "--cpus=1",
            "--tmpfs=/tmp:rw,nosuid,size=256m",
            "--mount", "type=bind,source=" + scan + ",target=/scan,readonly",
            "--mount", "type=bind,source=" + output + ",target=/out",
            "--mount", "type=bind,source=" + repository + ",target=/m2,readonly",
            "--entrypoint", "mvn", image, "-B", "-o", "-ntp",
            "-Dmaven.repo.local=/m2", "-f", "/scan/" + scan.relativize(pom).toString().replace('\\', '/'),
            "org.apache.maven.plugins:maven-dependency-plugin:3.9.0:copy-dependencies",
            "-DincludeScope=runtime", "-DoutputDirectory=/out"
        );
        try {
            Process process = new ProcessBuilder(command)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(180, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return new Result(0, "MAVEN_RESOLVE_TIMEOUT");
            }
            if (process.exitValue() != 0) {
                return new Result(0, "MAVEN_OFFLINE_RESOLUTION_FAILED");
            }
            try (var paths = Files.walk(output)) {
                long count = paths.filter(Files::isRegularFile)
                    .filter(p -> DependencyArtifactReader.isBinary(p.getFileName().toString()))
                    .count();
                if (count == 0) return new Result(0, "MAVEN_RESOLVED_ZERO_ARTIFACTS");
                if (count > 2000) return new Result(0, "MAVEN_RESOLVED_ARTIFACT_LIMIT");
                return new Result((int) count, null);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(0, "MAVEN_RESOLVE_INTERRUPTED");
        } finally {
            try {
                Process cleanup = new ProcessBuilder("docker", "rm", "-f", container)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
                if (!cleanup.waitFor(8, TimeUnit.SECONDS)) cleanup.destroyForcibly();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException ignored) {
                // Docker may be unavailable; the scan remains fail-closed.
            }
        }
    }
}
