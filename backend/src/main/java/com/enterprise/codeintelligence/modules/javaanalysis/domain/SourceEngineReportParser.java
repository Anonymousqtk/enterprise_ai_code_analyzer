package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.Signal;
import java.io.StringReader;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import tools.jackson.databind.ObjectMapper;

/** Safe schema-limited XML/JSON normalization. Native source/snippet is never persisted. */
public final class SourceEngineReportParser {
    public record Report(String version,int evidenceFiles,List<Signal> findings){}
    private SourceEngineReportParser(){}
    private static String path(String raw,Set<String> allowed){
        String normalized=raw.replace('\\','/');
        if(normalized.startsWith("/scan/"))normalized=normalized.substring(6);
        if(normalized.startsWith("scan/"))normalized=normalized.substring(5);
        if(!allowed.contains(normalized))throw new IllegalArgumentException("Unknown reported path");
        return normalized;
    }
    public static Report checkstyle(String xml,Set<String> allowed){
        if(xml.length()>2_000_000)throw new IllegalArgumentException("Oversized report");
        try{
            var factory=DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            var document=factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            var root=document.getDocumentElement();
            if(!"checkstyle".equals(root.getTagName()))
                throw new IllegalArgumentException("Unexpected XML root");
            var files=root.getElementsByTagName("file");
            var items=new ArrayList<Signal>();var seen=new HashSet<String>();
            if(files.getLength()>2000)throw new IllegalArgumentException("File cap exceeded");
            for(int i=0;i<files.getLength();i++){
                var file=(Element)files.item(i);
                String name=path(file.getAttribute("name"),allowed);
                seen.add(name);
                var errors=file.getElementsByTagName("error");
                for(int j=0;j<errors.getLength();j++){
                    var error=(Element)errors.item(j);
                    String source=error.getAttribute("source");
                    String rule=source.substring(source.lastIndexOf('.')+1);
                    if(rule.isBlank())rule="Checkstyle";
                    int line=Integer.parseInt(error.getAttribute("line"));
                    int priority="error".equalsIgnoreCase(error.getAttribute("severity"))?2:4;
                    add(items,rule,name,line,priority,"CHECKSTYLE_XML");
                }
            }
            String version=root.getAttribute("version");
            if(version.length()>80)version="unknown";
            return new Report(version,seen.size(),List.copyOf(items));
        }catch(IllegalArgumentException e){throw e;}
        catch(Exception e){throw new IllegalArgumentException("Invalid Checkstyle XML",e);}
    }
    public static Report semgrep(String json,ObjectMapper mapper,Set<String> allowed){
        if(json.length()>2_000_000)throw new IllegalArgumentException("Oversized report");
        var root=mapper.readTree(json);
        if(!root.path("results").isArray()||!root.path("errors").isArray())
            throw new IllegalArgumentException("Invalid Semgrep schema");
        if(root.path("errors").size()>0)throw new IllegalArgumentException("Semgrep scan errors");
        var items=new ArrayList<Signal>();var seen=new HashSet<String>();
        for(var finding:root.path("results")){
            String rule=finding.path("check_id").asText("");
            String file=path(finding.path("path").asText(""),allowed);
            int line=finding.path("start").path("line").asInt(0);
            String severity=finding.path("extra").path("severity").asText("");
            int priority="ERROR".equalsIgnoreCase(severity)?2:
                "WARNING".equalsIgnoreCase(severity)?3:5;
            add(items,rule,file,line,priority,"SEMGREP_JSON");
            seen.add(file);
        }
        return new Report("configured",seen.size(),List.copyOf(items));
    }
    private static void add(List<Signal> target,String rule,String file,int line,
            int priority,String kind){
        if(target.size()>=500||line<=0||rule.length()>160
            ||!rule.matches("[A-Za-z][A-Za-z0-9_.:/-]{1,159}"))
            throw new IllegalArgumentException("Invalid or excessive findings");
        if(target.stream().noneMatch(s->s.rule().equals(rule)
            &&s.path().equals(file)&&s.line()==line))
            target.add(new Signal(rule,file,line,priority,kind));
    }
}
