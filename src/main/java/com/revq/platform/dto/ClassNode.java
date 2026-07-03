package com.revq.platform.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * One reverse-engineered type (class, interface, enum, or record) discovered
 * by ReverseEngineeringService. This is the node shape rendered by the
 * dashboard's architecture graph view.
 */
public class ClassNode {

    private String qualifiedName;
    private String simpleName;
    private String packageName;
    private String kind; // CLASS, INTERFACE, ENUM, RECORD
    private String extendsType;
    private List<String> implementsTypes = new ArrayList<>();
    private int fieldCount;
    private int methodCount;
    private int linesOfCode;
    private int cyclomaticComplexity;
    private List<String> dependsOn = new ArrayList<>(); // qualified names this type references

    public String getQualifiedName() {
        return qualifiedName;
    }

    public void setQualifiedName(String qualifiedName) {
        this.qualifiedName = qualifiedName;
    }

    public String getSimpleName() {
        return simpleName;
    }

    public void setSimpleName(String simpleName) {
        this.simpleName = simpleName;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getExtendsType() {
        return extendsType;
    }

    public void setExtendsType(String extendsType) {
        this.extendsType = extendsType;
    }

    public List<String> getImplementsTypes() {
        return implementsTypes;
    }

    public void setImplementsTypes(List<String> implementsTypes) {
        this.implementsTypes = implementsTypes;
    }

    public int getFieldCount() {
        return fieldCount;
    }

    public void setFieldCount(int fieldCount) {
        this.fieldCount = fieldCount;
    }

    public int getMethodCount() {
        return methodCount;
    }

    public void setMethodCount(int methodCount) {
        this.methodCount = methodCount;
    }

    public int getLinesOfCode() {
        return linesOfCode;
    }

    public void setLinesOfCode(int linesOfCode) {
        this.linesOfCode = linesOfCode;
    }

    public int getCyclomaticComplexity() {
        return cyclomaticComplexity;
    }

    public void setCyclomaticComplexity(int cyclomaticComplexity) {
        this.cyclomaticComplexity = cyclomaticComplexity;
    }

    public List<String> getDependsOn() {
        return dependsOn;
    }

    public void setDependsOn(List<String> dependsOn) {
        this.dependsOn = dependsOn;
    }
}
