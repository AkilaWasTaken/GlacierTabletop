package dev.glacierlabs.glaciertabletop.runtime.table;

@FunctionalInterface
public interface TableText {
    String get(String key, String... replacements);
}
