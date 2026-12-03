package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Strict, bounded normalization of PMD JSON. No source code or secret values stored. */
public final class PmdReportParser {
    private PmdReportParser(){}
    public record Signal(String rule,String path,int line,int priority,String description){}
    public record Report(String version,List<Signal> signals,int examinedFiles){}
    public static Report parse(ObjectMapper mapper,String json,Set<String> expectedPaths){
        if(json==null||json.length()>2_000_000)throw new IllegalArgumentException("PMD output exceeds limit");
        JsonNode root=mapper.readTree(json);
        if(!root.isObject()||!root.path("files").isArray())
            throw new IllegalArgumentException("Unrecognized PMD JSON report");
        if(root.path("processingErrors").size()>0||root.path("configurationErrors").size()>0)
            throw new IllegalArgumentException("PMD reported processing errors");
        List<Signal> signals=new ArrayList<>();
        Set<String> seen=new HashSet<>();
        Set<String> visited=new HashSet<>();
        int total=0;
        for(JsonNode file:root.path("files")){
            if(++total>2000)throw new IllegalArgumentException("Too many report files");
            String path=file.path("filename").asText("").replace('\\','/');
            if(path.startsWith("/scan/"))path=path.substring("/scan/".length());
            if(path.startsWith("scan/"))path=path.substring("scan/".length());
            if(!expectedPaths.contains(path)||!visited.add(path))
                throw new IllegalArgumentException("PMD report contains unknown/duplicate source file");
            if(!file.path("violations").isArray())throw new IllegalArgumentException("Missing violations field");
            for(JsonNode violation:file.path("violations")){
                String rule=violation.path("rule").asText("");
                int line=violation.path("beginline").asInt(0);
                int priority=violation.path("priority").asInt(0);
                if(!rule.matches("[A-Za-z][A-Za-z0-9_-]{1,119}")||line<=0
                    ||priority<1||priority>5)throw new IllegalArgumentException("Invalid PMD finding");
                if(signals.size()>=500)throw new IllegalArgumentException("PMD finding cap exceeded");
                String key=rule+":"+path+":"+line;
                if(seen.add(key))signals.add(new Signal(rule,path,line,priority,
                    "PMD reported "+rule+"; inspect source at indicated line."));
            }
        }
        // PMD omits files without findings in some versions.
        String version=root.path("pmdVersion").asText("unknown");
        if(version.length()>80)version="unknown";
        return new Report(version,List.copyOf(signals),visited.size());
    }
}
