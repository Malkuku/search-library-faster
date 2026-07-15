package com.kat.system.document.chunk;

import java.text.Normalizer;
import java.util.Objects;

public final class TextNormalizer {

    public String normalize(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String nfc = Normalizer.normalize(text, Normalizer.Form.NFC);
        StringBuilder normalized = new StringBuilder(nfc.length());
        boolean inHorizontalWhitespace = false;

        for (int index = 0; index < nfc.length(); ) {
            int codePoint = nfc.codePointAt(index);
            index += Character.charCount(codePoint);

            if (codePoint == '\r') {
                if (index < nfc.length() && nfc.charAt(index) == '\n') {
                    index++;
                }
                normalized.append('\n');
                inHorizontalWhitespace = false;
            } else if (codePoint == '\n') {
                normalized.append('\n');
                inHorizontalWhitespace = false;
            } else if (isHorizontalWhitespace(codePoint)) {
                if (!inHorizontalWhitespace) {
                    normalized.append(' ');
                    inHorizontalWhitespace = true;
                }
            } else if (!isIllegalControl(codePoint)) {
                normalized.appendCodePoint(codePoint);
                inHorizontalWhitespace = false;
            }
        }
        return normalized.toString();
    }

    private boolean isHorizontalWhitespace(int codePoint) {
        return codePoint == '\t'
                || Character.getType(codePoint) == Character.SPACE_SEPARATOR;
    }

    private boolean isIllegalControl(int codePoint) {
        return codePoint == 0 || Character.isISOControl(codePoint);
    }
}
