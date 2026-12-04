package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Bounded external evidence normalization; no raw messages or source snippets persist. */
public final class ExternalReportParser {
    public record Issue(String rule,String path,String severity,String kind){}
    private ExternalReportParser(){}
    private static final int MAX_ISSUES=1000;
    public static List<Issue> dependencyCheck(String report,ObjectMapper json){
        if(report==null||report.length()>2_000_000)throw invalid("REPORT_SIZE");
        final JsonNode root;
        try{root=json.readTree(report);}catch(Exception e){throw invalid("REPORT_JSON_INVALID");}
        if(root==null||!root.path("dependencies").isArray())
            throw invalid("DEPENDENCY_REPORT_INVALID");
        List<Issue> findings=new ArrayList<>();
        if(root.path("dependencies").size()>2000)throw invalid("TOO_MANY_DEPENDENCIES");
        for(JsonNode dependency:root.path("dependencies")){
            String file=bounded(dependency.path("fileName").asText(""),200);
            if(file.isBlank())file="unknown-dependency";
            JsonNode vulnerabilities=dependency.path("vulnerabilities");
            if(!vulnerabilities.isMissingNode()&&!vulnerabilities.isArray())
                throw invalid("DEPENDENCY_REPORT_INVALID");
            for(JsonNode vulnerability:vulnerabilities){
                String cve=bounded(vulnerability.path("name").asText(""),80);
                if(!cve.matches("CVE-[0-9]{4}-[0-9]{4,}"))continue;
                String severity=bounded(vulnerability.path("severity").asText("UNKNOWN"),20);
                add(findings,new Issue(cve,file,severity,"DEPENDENCY_CVE"));
            }
        }
        return List.copyOf(findings);
    }
    public static List<Issue> sonarIssues(JsonNode root){
        if(root==null||!root.path("issues").isArray()||!root.path("total").canConvertToInt())
            throw invalid("SONAR_REPORT_INVALID");
        List<Issue> issues=new ArrayList<>();
        for(JsonNode item:root.path("issues")){
            String rule=bounded(item.path("rule").asText(""),100);
            String component=bounded(item.path("component").asText(""),250);
            if(rule.isBlank()||component.isBlank())throw invalid("SONAR_ISSUE_INVALID");
            String severity=bounded(item.path("severity").asText("UNKNOWN"),20);
            if(severity.isBlank())severity="UNKNOWN";
            add(issues,new Issue(rule,component,severity,"SONAR_ISSUE"));
        }
        return List.copyOf(issues);
    }
    private static void add(List<Issue> issues,Issue issue){
        if(issues.size()>=MAX_ISSUES)throw invalid("TOO_MANY_ISSUES");
        issues.add(issue);
    }
    private static String bounded(String text,int limit){
        if(text==null)return "";
        String safe=text.replaceAll("[\\p{Cntrl}]", "").trim();
        return safe.length()>limit?safe.substring(0,limit):safe;
    }
    private static IllegalArgumentException invalid(String code){
        return new IllegalArgumentException(code);
    }
}
