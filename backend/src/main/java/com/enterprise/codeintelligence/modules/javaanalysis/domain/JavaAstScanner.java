package com.enterprise.codeintelligence.modules.javaanalysis.domain;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseStart;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Position;
import com.github.javaparser.Providers;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.stmt.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.enterprise.codeintelligence.modules.javaanalysis.domain.JavaHeuristicScanner.Finding;
import java.util.*;

/** Parse untrusted bytes into a bounded AST; never execute or resolve user-provided classes. */
public final class JavaAstScanner {
    public static final String VERSION="p10-ast-1.0";
    public static final Set<String> RULES=Set.of("JAVA_UNUSED_IMPORT","JAVA_SQL_CONCAT",
        "JAVA_HARDCODED_SECRET","JAVA_COMPLEX_METHOD","JAVA_RESOURCE_LEAK");
    private static final int MAX_CHARS=128*1024;
    private static final int COMPLEXITY_THRESHOLD=10;
    private static final Set<String> RESOURCE_TYPES=Set.of("FileInputStream","FileOutputStream",
        "FileReader","FileWriter","BufferedReader","BufferedWriter","Socket",
        "RandomAccessFile","FileChannel","Connection","Statement","PreparedStatement");
    private static final Set<String> SECRET_KEYS=Set.of("password","passwd","apikey",
        "secretkey","accesstoken","clientsecret");
    private static final Set<String> EXAMPLE_VALUES=Set.of("password","changeme",
        "placeholder","yourpassword","notasecret","example123","dummyvalue");
    private JavaAstScanner() {}

    public static class ParseFailure extends RuntimeException {
        public ParseFailure(){super("Java source could not be fully parsed as Java 21");}
    }
    public static List<Finding> scan(String path,String source,Map<String,Boolean> enabled){
        if(source.length()>MAX_CHARS)throw new ParseFailure();
        var parser=new JavaParser(new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
        var result=parser.parse(ParseStart.COMPILATION_UNIT,Providers.provider(source));
        if(!result.isSuccessful()||result.getResult().isEmpty())throw new ParseFailure();
        CompilationUnit unit=result.getResult().orElseThrow();
        List<Finding> found=new ArrayList<>();
        if(on(enabled,"JAVA_UNUSED_IMPORT"))imports(path,unit,found);
        if(on(enabled,"JAVA_SQL_CONCAT"))sqlConcatenation(path,unit,found);
        if(on(enabled,"JAVA_HARDCODED_SECRET"))hardcodedSecrets(path,unit,found);
        if(on(enabled,"JAVA_COMPLEX_METHOD"))complexMethods(path,unit,found);
        if(on(enabled,"JAVA_RESOURCE_LEAK"))resourceLifetime(path,unit,found);
        // DB has a uniqueness constraint for rule + file + line.
        Map<String,Finding> unique=new LinkedHashMap<>();
        for(Finding item:found)unique.putIfAbsent(item.ruleCode()+":"+item.line(),item);
        return List.copyOf(unique.values());
    }
    private static boolean on(Map<String,Boolean> selection,String code){
        return Boolean.TRUE.equals(selection.get(code));
    }
    private static int line(Node node){
        return node.getBegin().map(position->position.line).orElse(1);
    }
    private static void add(List<Finding> out,String rule,String path,Node node,
                            String description,String kind){
        out.add(new Finding(rule,path,line(node),description,kind,"LOW"));
    }
    private static void imports(String path,CompilationUnit unit,List<Finding> out){
        for(var declaration:unit.getImports()){
            if(declaration.isAsterisk()||declaration.isStatic())continue;
            String full=declaration.getNameAsString();
            String simple=full.substring(full.lastIndexOf('.')+1);
            boolean used=unit.findAll(ClassOrInterfaceType.class).stream()
                .anyMatch(type->type.getNameAsString().equals(simple));
            used|=unit.findAll(NameExpr.class).stream()
                .anyMatch(name->name.getNameAsString().equals(simple));
            used|=unit.findAll(AnnotationExpr.class).stream()
                .anyMatch(annotation->annotation.getNameAsString().equals(simple));
            if(!used)add(out,"JAVA_UNUSED_IMPORT",path,declaration,
                "Import appears unused in AST references; verify type resolution.",
                "AST_IMPORT_REFERENCE");
        }
    }
    private static void sqlConcatenation(String path,CompilationUnit unit,List<Finding> out){
        for(var expression:unit.findAll(BinaryExpr.class)){
            if(expression.getOperator()!=BinaryExpr.Operator.PLUS)continue;
            boolean sql=expression.findAll(StringLiteralExpr.class).stream()
                .map(StringLiteralExpr::asString).map(String::stripLeading)
                .map(value->value.toLowerCase(Locale.ROOT))
                .anyMatch(value->value.matches("^(select|insert|update|delete)\\b.*"));
            if(!sql)continue;
            // Require an expression that is not entirely literal-to-literal concatenation.
            boolean dynamic=expression.findAll(NameExpr.class).size()>0
                ||expression.findAll(MethodCallExpr.class).size()>0;
            if(dynamic)add(out,"JAVA_SQL_CONCAT",path,expression,
                "Dynamic SQL expression; inspect parameterization and data origin.",
                "AST_DYNAMIC_SQL_PLUS");
        }
    }
    private static void hardcodedSecrets(String path,CompilationUnit unit,List<Finding> out){
        for(var variable:unit.findAll(com.github.javaparser.ast.body.VariableDeclarator.class)){
            String name=variable.getNameAsString().toLowerCase(Locale.ROOT)
                .replace("_","").replace("-","");
            if(!SECRET_KEYS.contains(name)||variable.getInitializer().isEmpty()
                ||!variable.getInitializer().orElseThrow().isStringLiteralExpr())continue;
            String literal=variable.getInitializer().orElseThrow().asStringLiteralExpr().asString();
            if(literal.length()<8||EXAMPLE_VALUES.contains(literal.toLowerCase(Locale.ROOT)))
                continue;
            add(out,"JAVA_HARDCODED_SECRET",path,variable,
                "Potential credential literal; value redacted and never stored.",
                "AST_SECRET_LITERAL_REDACTED");
        }
    }
    private static void complexMethods(String path,CompilationUnit unit,List<Finding> out){
        for(var method:unit.findAll(MethodDeclaration.class)){
            int branches=1+method.findAll(IfStmt.class).size()
                +method.findAll(ForStmt.class).size()+method.findAll(ForEachStmt.class).size()
                +method.findAll(WhileStmt.class).size()+method.findAll(DoStmt.class).size()
                +method.findAll(CatchClause.class).size()
                +method.findAll(ConditionalExpr.class).size();
            branches+=method.findAll(BinaryExpr.class).stream()
                .filter(e->e.getOperator()==BinaryExpr.Operator.AND
                    ||e.getOperator()==BinaryExpr.Operator.OR).count();
            branches+=method.findAll(SwitchEntry.class).stream()
                .filter(entry->!entry.getLabels().isEmpty()).count();
            if(branches>COMPLEXITY_THRESHOLD)add(out,"JAVA_COMPLEX_METHOD",path,method,
                "Method has estimated cyclomatic complexity above 10; review branching.",
                "AST_APPROX_COMPLEXITY");
        }
    }
    private static void resourceLifetime(String path,CompilationUnit unit,List<Finding> out){
        for(var variable:unit.findAll(com.github.javaparser.ast.body.VariableDeclarator.class)){
            var initializer=variable.getInitializer();
            if(initializer.isEmpty()||!initializer.get().isObjectCreationExpr())continue;
            String type=initializer.get().asObjectCreationExpr().getType().getNameAsString();
            if(!RESOURCE_TYPES.contains(type))continue;
            if(variable.findAncestor(TryStmt.class).stream().anyMatch(tryStmt->
                tryStmt.getResources().stream().anyMatch(res->
                    res.findAll(com.github.javaparser.ast.body.VariableDeclarator.class)
                        .contains(variable))))continue;
            var parentMethod=variable.findAncestor(MethodDeclaration.class);
            if(parentMethod.isEmpty())continue;
            String name=variable.getNameAsString();
            boolean closed=parentMethod.get().findAll(MethodCallExpr.class).stream()
                .anyMatch(call->call.getNameAsString().equals("close")
                    &&call.getScope().map(Object::toString).orElse("").equals(name));
            boolean returned=parentMethod.get().findAll(ReturnStmt.class).stream()
                .anyMatch(statement->statement.getExpression()
                    .map(Object::toString).orElse("").equals(name));
            if(!closed&&!returned)add(out,"JAVA_RESOURCE_LEAK",path,variable,
                "Potential unclosed resource; manual control-flow review required.",
                "AST_RESOURCE_LIFETIME_SIGNAL");
        }
    }
}
