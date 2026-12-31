package com.prreview.model;

import java.util.List;

/** One file changed in a pull request, as returned by GitHub's "list files" API. */
public class FileDiff {

    private String filename;
    private String status; // added, removed, modified, renamed
    private int additions;
    private int deletions;
    private String patch; // unified diff hunk text (may be null for binary/huge files)

    /** Added (right-side) lines eligible for inline comments, computed from the patch. */
    private List<AddedLine> addedLines;

    public FileDiff() {
    }

    public FileDiff(String filename, String status, int additions, int deletions, String patch) {
        this.filename = filename;
        this.status = status;
        this.additions = additions;
        this.deletions = deletions;
        this.patch = patch;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getAdditions() {
        return additions;
    }

    public void setAdditions(int additions) {
        this.additions = additions;
    }

    public int getDeletions() {
        return deletions;
    }

    public void setDeletions(int deletions) {
        this.deletions = deletions;
    }

    public String getPatch() {
        return patch;
    }

    public void setPatch(String patch) {
        this.patch = patch;
    }

    public List<AddedLine> getAddedLines() {
        return addedLines;
    }

    public void setAddedLines(List<AddedLine> addedLines) {
        this.addedLines = addedLines;
    }

    /** A single added line in the new version of the file, with its line number and content. */
    public record AddedLine(int newLineNumber, String content) {
    }
}

