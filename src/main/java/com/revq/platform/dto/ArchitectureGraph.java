package com.revq.platform.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Full output of one reverse-engineering pass: every discovered type plus
 * a package-level rollup used to render the dependency graph without
 * overwhelming the UI with thousands of class-level nodes on large repos.
 */
public class ArchitectureGraph {

    private List<ClassNode> classes = new ArrayList<>();
    private Map<String, Integer> classesPerPackage = new TreeMap<>();
    private Map<String, Long> locPerPackage = new TreeMap<>();
    private List<PackageEdge> packageDependencies = new ArrayList<>();

    public List<ClassNode> getClasses() {
        return classes;
    }

    public void setClasses(List<ClassNode> classes) {
        this.classes = classes;
    }

    public Map<String, Integer> getClassesPerPackage() {
        return classesPerPackage;
    }

    public void setClassesPerPackage(Map<String, Integer> classesPerPackage) {
        this.classesPerPackage = classesPerPackage;
    }

    public Map<String, Long> getLocPerPackage() {
        return locPerPackage;
    }

    public void setLocPerPackage(Map<String, Long> locPerPackage) {
        this.locPerPackage = locPerPackage;
    }

    public List<PackageEdge> getPackageDependencies() {
        return packageDependencies;
    }

    public void setPackageDependencies(List<PackageEdge> packageDependencies) {
        this.packageDependencies = packageDependencies;
    }

    /** A directed edge: `count` classes in `fromPackage` reference types in `toPackage`. */
    public static class PackageEdge {
        private String fromPackage;
        private String toPackage;
        private int weight;

        public PackageEdge() {
        }

        public PackageEdge(String fromPackage, String toPackage, int weight) {
            this.fromPackage = fromPackage;
            this.toPackage = toPackage;
            this.weight = weight;
        }

        public String getFromPackage() {
            return fromPackage;
        }

        public void setFromPackage(String fromPackage) {
            this.fromPackage = fromPackage;
        }

        public String getToPackage() {
            return toPackage;
        }

        public void setToPackage(String toPackage) {
            this.toPackage = toPackage;
        }

        public int getWeight() {
            return weight;
        }

        public void setWeight(int weight) {
            this.weight = weight;
        }
    }
}
