package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Bounded, conservative lexical signals; NOT an AST, taint analysis or Java execution. */
public final class JavaHeuristicScanner {
    private static final Pattern IMPORT=Pattern.compile("^\\s*import\\s+(?:static\\s+)?[\\w.]+\\s*;\\s*$");
    private static final Pattern SECRET=Pattern.compile(
        "(?i)\\b(?:password|passwd|api_?key|secret_?key|access_?token)\\b\\s*=\\s*\"([^\"\\r\\n]{8,128})\"");
    private static final Set<String> PLACEHOLDERS=Set.of("password","changeme","placeholder",
        "your_password","notasecret","example123","dummyvalue");
    private JavaHeuristicScanner() {}
    public record Finding(String ruleCode,String path,int line,String description,
                          String evidenceKind,String confidence) {}
    public static List<Finding> scan(String path,String source,Map<String,Boolean> active){
        if(source.length()>131072) throw new IllegalArgumentException("Source preview too large");
        var result=new ArrayList<Finding>();
        String[] lines=source.split("\\n",-1);
        for(int i=0;i<lines.length;i++){
            String line=lines[i];
            if(line.length()>4096)continue;
            String trim=line.strip();
            if(trim.startsWith("//")||trim.startsWith("*")||trim.startsWith("/*"))continue;
            if(Boolean.TRUE.equals(active.get("JAVA_SQL_CONCAT"))
                &&looksLikeSqlConcat(line)){
                result.add(new Finding("JAVA_SQL_CONCAT",path,i+1,
                    "Possible SQL string concatenation; verify parameter binding and input origin.",
                    "SQL_LITERAL_PLUS","LOW"));
            }
            if(Boolean.TRUE.equals(active.get("JAVA_HARDCODED_SECRET"))){
                var matcher=SECRET.matcher(line);
                if(matcher.find()&&!PLACEHOLDERS.contains(matcher.group(1).toLowerCase(Locale.ROOT))){
                    result.add(new Finding("JAVA_HARDCODED_SECRET",path,i+1,
                        "Possible credential literal; inspect securely. Literal value is never persisted.",
                        "ASSIGNMENT_LITERAL_REDACTED","LOW"));
                }
            }
        }
        if(Boolean.TRUE.equals(active.get("JAVA_UNUSED_IMPORT"))) scanImports(path,source,lines,result);
        return List.copyOf(result);
    }
    private static boolean looksLikeSqlConcat(String line){
        String lower=line.toLowerCase(Locale.ROOT);
        if(!line.contains("\"")||!line.contains("+"))return false;
        return lower.contains("\"select ")||lower.contains("\"insert ")
            ||lower.contains("\"update ")||lower.contains("\"delete ");
    }
    private static void scanImports(String path,String source,String[] lines,List<Finding> out){
        if(source.length()>32768)return; // token matching is bounded but not semantic.
        for(int i=0;i<lines.length;i++){
            String line=lines[i];
            if(line.length()>512||!IMPORT.matcher(line).matches()||line.contains("*"))continue;
            String cleaned=line.strip().replaceFirst("^import\\s+(static\\s+)?","")
                .replace(";","").strip();
            String symbol=cleaned.substring(cleaned.lastIndexOf('.')+1);
            if(symbol.isBlank()||!Character.isUpperCase(symbol.charAt(0)))continue;
            int first=source.indexOf(symbol);
            if(first<0)continue;
            int second=source.indexOf(symbol,first+symbol.length());
            if(second<0) out.add(new Finding("JAVA_UNUSED_IMPORT",path,i+1,
                "Import appears unused in this file; lexical signal only.",
                "SINGLE_IDENTIFIER_OCCURRENCE","LOW"));
        }
    }
}
