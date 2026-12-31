package com.prreview.service;

import com.prreview.model.FileDiff;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiffParserServiceTest {

    private final DiffParserService parser = new DiffParserService();

    @Test
    void parsesAddedLinesWithCorrectNewFileLineNumbers() {
        String patch = """
                @@ -10,3 +10,5 @@ public class Foo {
                 public void bar() {
                -    oldCall();
                +    newCall();
                +    anotherNewLine();
                 }
                """;
        FileDiff fileDiff = new FileDiff("Foo.java", "modified", 2, 1, patch);

        parser.populateAddedLines(fileDiff);

        assertEquals(2, fileDiff.getAddedLines().size());
        assertEquals(11, fileDiff.getAddedLines().get(0).newLineNumber());
        assertTrue(fileDiff.getAddedLines().get(0).content().contains("newCall"));
        assertEquals(12, fileDiff.getAddedLines().get(1).newLineNumber());
    }

    @Test
    void emptyPatchYieldsNoAddedLines() {
        FileDiff fileDiff = new FileDiff("Foo.java", "modified", 0, 0, null);
        parser.populateAddedLines(fileDiff);
        assertTrue(fileDiff.getAddedLines().isEmpty());
    }
}

