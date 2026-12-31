package com.prreview.service;

import com.prreview.model.FileDiff;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses GitHub's unified-diff "patch" text for a file into a list of added
 * (right-side) lines with their new-file line numbers, so the LLM's findings
 * (which reference line numbers) can be mapped back to valid inline comment
 * positions accepted by the GitHub review API.
 */
@Service
public class DiffParserService {

    private static final Pattern HUNK_HEADER = Pattern.compile("^@@ -(\\d+)(?:,\\d+)? \\+(\\d+)(?:,\\d+)? @@.*");

    public void populateAddedLines(FileDiff fileDiff) {
        List<FileDiff.AddedLine> addedLines = new ArrayList<>();
        String patch = fileDiff.getPatch();
        if (patch == null || patch.isBlank()) {
            fileDiff.setAddedLines(addedLines);
            return;
        }

        int newLine = 0;
        for (String rawLine : patch.split("\n", -1)) {
            Matcher m = HUNK_HEADER.matcher(rawLine);
            if (m.matches()) {
                newLine = Integer.parseInt(m.group(2));
                continue;
            }
            if (rawLine.startsWith("+++") || rawLine.startsWith("---")) {
                continue;
            }
            if (rawLine.startsWith("+")) {
                addedLines.add(new FileDiff.AddedLine(newLine, rawLine.substring(1)));
                newLine++;
            } else if (rawLine.startsWith("-")) {
                // removed line - doesn't consume a new-file line number
            } else {
                // context line - present in both old and new file
                newLine++;
            }
        }
        fileDiff.setAddedLines(addedLines);
    }

    /** Builds a compact, line-numbered excerpt of the diff for the LLM prompt. */
    public String renderNumberedPatch(FileDiff fileDiff) {
        if (fileDiff.getAddedLines() == null || fileDiff.getAddedLines().isEmpty()) {
            return fileDiff.getPatch() == null ? "" : fileDiff.getPatch();
        }
        StringBuilder sb = new StringBuilder();
        for (FileDiff.AddedLine line : fileDiff.getAddedLines()) {
            sb.append(line.newLineNumber()).append(": ").append(line.content()).append('\n');
        }
        return sb.toString();
    }
}

