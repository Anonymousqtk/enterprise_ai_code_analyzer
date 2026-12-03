package com.enterprise.codeintelligence.modules.explorer.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded lexical indexing, not executable source, compiler or AST parser. */
public final class SourceLexicalParser {
    private static final Pattern JAVA_IMPORT=Pattern.compile("(?m)^\\s*import\\s+(?:static\\s+)?([\\w.*]+)\\s*;");
    private static final Pattern PY_IMPORT=Pattern.compile("(?m)^\\s*(?:from\\s+([\\w.]+)\\s+import|import\\s+([\\w.]+))");
    private static final Pattern JS_IMPORT=Pattern.compile("(?m)\\b(?:from\\s+|require\\s*\\(\\s*|import\\s*\\(\\s*)['\"]([^'\"]+)['\"]");
    private static final Pattern CSHARP_USING=Pattern.compile("(?m)^\\s*using\\s+([\\w.]+)\\s*;");
    private static final Pattern DECLARATION=Pattern.compile("(?m)\\b(class|interface|enum|record|def|function)\\s+[A-Za-z_][\\w]*");
    private static final Pattern PACKAGE_SECTIONS=Pattern.compile(
        "\"(?:dependencies|devDependencies|peerDependencies|optionalDependencies)\"\\s*:\\s*\\{([^{}]{0,65536})\\}");
    private static final Pattern PACKAGE_ITEM=Pattern.compile(
        "\"((?:@[^\"/]+/)?[A-Za-z0-9_.-]+)\"\\s*:\\s*\"[^\"]{1,100}\"");
    private static final Pattern MAVEN_BLOCK=Pattern.compile("(?s)<dependency>\\s*(.*?)\\s*</dependency>");
    private static final Pattern MAVEN_GROUP=Pattern.compile("<groupId>\\s*([\\w.-]+)\\s*</groupId>");
    private static final Pattern MAVEN_ARTIFACT=Pattern.compile("<artifactId>\\s*([\\w.-]+)\\s*</artifactId>");
    private static final int MAX_REFERENCES_PER_FILE=80;

    private SourceLexicalParser() {}
    public record Parsed(int symbols,List<Reference> references) {}
    public record Reference(String kind,String reference) {}

    public static Parsed parse(String path,String language,String text) {
        if("Other".equals(language)) return new Parsed(0,List.of());
        int symbols=0;Matcher declarations=DECLARATION.matcher(text);
        while(declarations.find()&&symbols<10000) symbols++;
        Set<Reference> references=new LinkedHashSet<>();
        Pattern imports=switch(language) {
            case "Java"->JAVA_IMPORT;
            case "Python"->PY_IMPORT;
            case "TypeScript","JavaScript"->JS_IMPORT;
            case "C#"->CSHARP_USING;
            default->null;
        };
        if(imports!=null) {
            Matcher matcher=imports.matcher(text);
            while(matcher.find()&&references.size()<MAX_REFERENCES_PER_FILE) {
                String ref=first(matcher);
                append(references,"IMPORT",ref);
            }
        }
        if(path.endsWith("package.json")) {
            // Only dependency sections: do not mistake package name or scripts for deps.
            Matcher sections=PACKAGE_SECTIONS.matcher(text);
            while(sections.find()&&references.size()<MAX_REFERENCES_PER_FILE) {
                Matcher items=PACKAGE_ITEM.matcher(sections.group(1));
                while(items.find()&&references.size()<MAX_REFERENCES_PER_FILE)
                    append(references,"MANIFEST",items.group(1));
            }
        }
        if(path.endsWith("pom.xml")) {
            Matcher matcher=MAVEN_BLOCK.matcher(text);
            while(matcher.find()&&references.size()<MAX_REFERENCES_PER_FILE) {
                Matcher group=MAVEN_GROUP.matcher(matcher.group(1));
                Matcher artifact=MAVEN_ARTIFACT.matcher(matcher.group(1));
                if(group.find()&&artifact.find())
                    append(references,"MANIFEST",group.group(1)+":"+artifact.group(1));
            }
        }
        return new Parsed(symbols,new ArrayList<>(references));
    }

    private static String first(Matcher matcher) {
        for(int i=1;i<=matcher.groupCount();i++)
            if(matcher.group(i)!=null) return matcher.group(i);
        return "";
    }
    private static void append(Set<Reference> found,String kind,String value) {
        if(value!=null&&!value.isBlank()&&value.length()<=240)
            found.add(new Reference(kind,value));
    }
}
