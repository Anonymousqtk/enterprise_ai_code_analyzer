package com.enterprise.codeintelligence.modules.explorer.domain;

import java.util.Locale;

public final class SourceLanguageCatalog {
    private SourceLanguageCatalog() {}

    public static String detect(String path) {
        String name=path.toLowerCase(Locale.ROOT);
        if(name.endsWith(".java")) return "Java";
        if(name.endsWith(".kt")||name.endsWith(".kts")) return "Kotlin";
        if(name.endsWith(".cs")) return "C#";
        if(name.endsWith(".py")) return "Python";
        if(name.endsWith(".tsx")||name.endsWith(".ts")) return "TypeScript";
        if(name.endsWith(".jsx")||name.endsWith(".js")||name.endsWith(".mjs")) return "JavaScript";
        if(name.endsWith(".sql")) return "SQL";
        if(name.endsWith(".go")) return "Go";
        if(name.endsWith(".cpp")||name.endsWith(".cc")||name.endsWith(".hpp")) return "C++";
        if(name.endsWith(".c")||name.endsWith(".h")) return "C";
        if(name.endsWith(".rs")) return "Rust";
        if(name.endsWith(".rb")) return "Ruby";
        if(name.endsWith(".php")) return "PHP";
        if(name.endsWith(".swift")) return "Swift";
        if(name.endsWith(".xml")||name.endsWith(".pom")) return "XML";
        if(name.endsWith(".json")) return "JSON";
        if(name.endsWith(".yml")||name.endsWith(".yaml")) return "YAML";
        if(name.endsWith(".md")) return "Markdown";
        if(name.endsWith(".sh")||name.endsWith(".ps1")) return "Shell";
        return "Other";
    }
}
