package com.enterprise.codeintelligence.modules.javaanalysis.infrastructure;

import java.io.IOException;
import java.nio.file.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Offline, fail-closed check for an external parent POM explicitly selected by Maven. */
final class MavenParentCacheVerifier {
    private static final Logger LOG = LoggerFactory.getLogger(MavenParentCacheVerifier.class);
    private MavenParentCacheVerifier() {}

    static String check(Path pom, Path cache) throws IOException {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            var document = builder.parse(pom.toFile());
            var root = document.getDocumentElement();
            var parent = child(root, "parent");
            if (parent == null) return null;

            var relative = child(parent, "relativePath");
            // Absent/relative parents may refer to source files in the snapshot.
            if (relative == null || !relative.getTextContent().isBlank()) return null;

            String group = value(parent, "groupId");
            String artifact = value(parent, "artifactId");
            String version = value(parent, "version");
            if (!group.matches("[A-Za-z0-9_.-]{1,160}")
                    || !artifact.matches("[A-Za-z0-9_.-]{1,160}")
                    || !version.matches("[A-Za-z0-9_.-]{1,80}"))
                return "MAVEN_PARENT_COORDINATES_UNRESOLVED";
            Path candidate = cache;
            for (String segment : group.split("\\.")) candidate = candidate.resolve(segment);
            candidate = candidate.resolve(artifact).resolve(version)
                .resolve(artifact + "-" + version + ".pom").normalize();
            if (!candidate.startsWith(cache)) return "MAVEN_PARENT_COORDINATES_UNRESOLVED";
            if (Files.isRegularFile(candidate) && !Files.isSymbolicLink(candidate)) return null;
            // Only validated Maven coordinates, never raw XML or credentials.
            LOG.warn("P10 Maven parent POM missing: coordinates={}:{}:{}, expectedFile={}, snapshotPom={}",
                group, artifact, version, candidate, pom);
            return "MAVEN_PARENT_CACHE_MISSING";
        } catch (Exception error) {
            if (error instanceof IOException io) throw io;
            return "MAVEN_PARENT_POM_INVALID";
        }
    }

    private static Element child(Element parent, String name) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element element && element.getLocalName() != null
                    && name.equals(element.getLocalName())) return element;
            else if (n instanceof Element element && name.equals(element.getNodeName()))
                return element;
        return null;
    }

    private static String value(Element parent, String name) {
        Element element = child(parent, name);
        return element == null ? "" : element.getTextContent().trim();
    }
}
