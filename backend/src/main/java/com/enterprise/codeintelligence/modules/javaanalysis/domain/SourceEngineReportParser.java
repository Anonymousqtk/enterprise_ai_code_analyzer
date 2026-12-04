package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import com.enterprise.codeintelligence.modules.javaanalysis.api.SourceEngineDtos.Signal;
import java.io.StringReader;
import java.util.regex.Pattern;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import tools.jackson.databind.ObjectMapper;

/** Safe schema-limited XML/JSON normalization. Native source/snippet is never persisted. */
public final class SourceEngineReportParser {
    /** Native Checkstyle stdout may contain a documented non-XML footer. */
    public record Report(String version,int evidenceFiles,List<Signal> findings,int auditErrors){}
    public static final class InvalidReport extends IllegalArgumentException {
        private final String code;
        public InvalidReport(String code){super(code);this.code=code;}
        public String code(){return code;}
    }
    private static final int MAX_FINDINGS=5000;
    private static final int MAX_REPORT_CHARS=8_000_000;
    private static final Pattern CHECKSTYLE_FOOTER=Pattern.compile(
        "\\s*Checkstyle ends with ([0-9]{1,8}) errors?\\.\\s*");

    private SourceEngineReportParser(){}
    private static String path(String raw,Set<String> allowed){
        String normalized=raw.replace('\\','/');
        if(normalized.startsWith("/scan/"))normalized=normalized.substring(6);
        if(normalized.startsWith("scan/"))normalized=normalized.substring(5);
        if(!allowed.contains(normalized))throw new InvalidReport("REPORT_UNKNOWN_FILE");
        return normalized;
    }
    public static Report checkstyle(String output,Set<String> allowed){
        if(output==null||output.length()>MAX_REPORT_CHARS)
            throw new InvalidReport("REPORT_TOO_LARGE");
        // Checkstyle may append "Checkstyle ends with N errors." to XML stdout.
        // Never silently discard arbitrary output after the closing tag.
        int end=output.lastIndexOf("</checkstyle>");
        if(end<0)throw new InvalidReport("CHECKSTYLE_XML_MISSING");
        end+="</checkstyle>".length();
        String trailing=output.substring(end);
        int footerErrors=-1;
        if(!trailing.isBlank()){
            var match=CHECKSTYLE_FOOTER.matcher(trailing);
            if(!match.matches())throw new InvalidReport("CHECKSTYLE_UNEXPECTED_STDOUT");
            try{footerErrors=Integer.parseInt(match.group(1));}
            catch(NumberFormatException e){throw new InvalidReport("CHECKSTYLE_INVALID_FOOTER");}
        }
        try{
            var factory=DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl",true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities",false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities",false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD,"");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA,"");
            var document=factory.newDocumentBuilder().parse(
                new InputSource(new StringReader(output.substring(0,end))));
            var root=document.getDocumentElement();
            if(!"checkstyle".equals(root.getTagName()))
                throw new InvalidReport("CHECKSTYLE_XML_ROOT_INVALID");
            var files=root.getElementsByTagName("file");
            var items=new ArrayList<Signal>();var seen=new HashSet<String>();
            int errors=0;
            if(files.getLength()>10_000)throw new InvalidReport("REPORT_TOO_MANY_FILES");
            for(int i=0;i<files.getLength();i++){
                var file=(Element)files.item(i);
                String name=path(file.getAttribute("name"),allowed);
                seen.add(name);
                var violations=file.getElementsByTagName("error");
                for(int j=0;j<violations.getLength();j++){
                    var violation=(Element)violations.item(j);
                    if("error".equalsIgnoreCase(violation.getAttribute("severity")))errors++;
                    String source=violation.getAttribute("source");
                    String rule=source.substring(source.lastIndexOf('.')+1);
                    if(rule.isBlank())rule="Checkstyle";
                    int line;
                    String location=violation.getAttribute("line");
                    try{line=location.isBlank()?0:Integer.parseInt(location);}
                    catch(NumberFormatException e){throw new InvalidReport("CHECKSTYLE_LINE_INVALID");}
                    int priority="error".equalsIgnoreCase(violation.getAttribute("severity"))?2:4;
                    add(items,rule,name,line,priority,
                        line==0?"CHECKSTYLE_FILE":"CHECKSTYLE_XML");
                }
            }
            if(footerErrors>=0&&footerErrors!=errors)
                throw new InvalidReport("CHECKSTYLE_ERROR_COUNT_MISMATCH");
            String version=root.getAttribute("version");
            if(version.length()>80)version="unknown";
            return new Report(version,seen.size(),List.copyOf(items),errors);
        }catch(InvalidReport e){throw e;}
        catch(IllegalArgumentException e){throw new InvalidReport("CHECKSTYLE_REPORT_INVALID");}
        catch(Exception e){throw new InvalidReport("CHECKSTYLE_XML_MALFORMED");}
    }
    public static Report semgrep(String json,ObjectMapper mapper,Set<String> allowed){
        if(json==null||json.length()>MAX_REPORT_CHARS)
            throw new InvalidReport("REPORT_TOO_LARGE");
        final tools.jackson.databind.JsonNode root;
        try{root=mapper.readTree(json);}
        catch(RuntimeException e){throw new InvalidReport("SEMGREP_JSON_MALFORMED");}
        if(root==null||!root.path("results").isArray()||!root.path("errors").isArray())
            throw new InvalidReport("SEMGREP_SCHEMA_INVALID");
        if(root.path("errors").size()>0)throw new InvalidReport("SEMGREP_SCAN_ERRORS");
        var scanned=root.path("paths").path("scanned");
        if(!scanned.isArray())throw new InvalidReport("SEMGREP_COVERAGE_MISSING");
        var verified=new HashSet<String>();
        for(var target:scanned){
            if(!target.isTextual())throw new InvalidReport("SEMGREP_COVERAGE_INVALID");
            verified.add(path(target.asText(),allowed));
        }
        if(verified.isEmpty()||!verified.containsAll(allowed))
            throw new InvalidReport("SEMGREP_COVERAGE_INCOMPLETE");
        var items=new ArrayList<Signal>();
        for(var finding:root.path("results")){
            String rule=finding.path("check_id").asText("");
            String file=path(finding.path("path").asText(""),allowed);
            if(!verified.contains(file))throw new InvalidReport("SEMGREP_FINDING_UNSCANNED");
            int line=finding.path("start").path("line").asInt(0);
            String severity=finding.path("extra").path("severity").asText("");
            int priority="ERROR".equalsIgnoreCase(severity)?2:
                "WARNING".equalsIgnoreCase(severity)?3:5;
            add(items,rule,file,line,priority,"SEMGREP_JSON");
        }
        return new Report(root.path("version").asText("unknown"),
            verified.size(),List.copyOf(items),0);
    }
    private static boolean validRule(String rule,boolean semgrep){
        if(rule==null||rule.isBlank()||rule.length()>160)return false;
        if(semgrep)return rule.matches("[A-Za-z0-9_][A-Za-z0-9_.:/\\\\$-]{0,159}");
        // Checkstyle source identifiers can contain plugin-specific symbols.
        // Keep the native ID (no synthetic replacement), reject non-printable content.
        return rule.codePoints().noneMatch(cp->Character.isISOControl(cp)
            ||Character.isWhitespace(cp)||Character.isSurrogate((char)cp));
    }
    private static void add(List<Signal> target,String rule,String file,int line,
            int priority,String kind){
        if(target.size()>=MAX_FINDINGS)throw new InvalidReport("REPORT_TOO_MANY_FINDINGS");
        String prefix="SEMGREP_JSON".equals(kind)?"SEMGREP":"CHECKSTYLE";
        if(line<0||("SEMGREP".equals(prefix)&&line==0))
            throw new InvalidReport(prefix+"_LINE_INVALID");
        if(!validRule(rule,"SEMGREP".equals(prefix)))
            throw new InvalidReport(prefix+"_RULE_INVALID");
        if(target.stream().noneMatch(s->s.rule().equals(rule)
            &&s.path().equals(file)&&s.line()==line))
            target.add(new Signal(rule,file,line,priority,kind));
    }
}
