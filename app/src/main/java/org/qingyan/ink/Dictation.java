// SPDX-License-Identifier: LicenseRef-MITNC-1.0
package org.qingyan.ink;

/** An explicit edit freezes the prefix the user saw. Later hypotheses own only the suffix. */
final class Dictation {
    // Never expose the source text to the destination editor during translation.
    // ChatGPT can lose provisional text, so commit its transcript exactly once.
    static boolean panelPreview(String owner, boolean draft, boolean polish, int language) {
        return draft || polish || language >= 0 || "com.openai.chatgpt".equals(owner);
    }
    // Only the standalone voice panel owns the saved translation target.
    // Space always dictates. An open 文A draft handles translation separately.
    static int outputLanguage(boolean fromSpace, boolean draft, int saved) {
        return fromSpace || draft ? -1 : saved;
    }

    private String raw="", fixed="";
    private int boundary;
    private boolean edited;

    boolean edited() { return edited; }
    String revise(String hypothesis) {
        raw=hypothesis;
        if(!edited) return raw;
        int count=raw.codePointCount(0,raw.length());
        return count<=boundary ? fixed : fixed+raw.substring(raw.offsetByCodePoints(0,boundary));
    }
    String edit(String insert) {
        String current=revise(raw);
        if(insert==null && current.isEmpty()) return current;
        fixed=insert!=null?current+insert:current.substring(0,current.offsetByCodePoints(current.length(),-1));
        boundary=Math.max(boundary,raw.codePointCount(0,raw.length()));
        edited=true;
        return fixed;
    }
}
