package com.moema.tessel.attendance;

import com.moema.tessel.common.ApiException;

/**
 * Checks an uploaded attachment. The file type comes from the file's first bytes,
 * not from its name or what the browser claims, so a renamed script can't get in.
 */
public final class UploadRules {

    public static final int MAX_BYTES = 2 * 1024 * 1024;

    private UploadRules() {
    }

    /** Returns the real content type, or throws a 400 the user can read. */
    public static String checkedContentType(byte[] data) {
        if (data.length == 0) {
            throw ApiException.badRequest("The file is empty");
        }
        if (data.length > MAX_BYTES) {
            throw ApiException.badRequest("The file is larger than 2 MB");
        }
        if (startsWith(data, 0x25, 0x50, 0x44, 0x46)) { // %PDF
            return "application/pdf";
        }
        if (startsWith(data, 0x89, 0x50, 0x4E, 0x47)) { // .PNG
            return "image/png";
        }
        if (startsWith(data, 0xFF, 0xD8, 0xFF)) { // JPEG
            return "image/jpeg";
        }
        throw ApiException.badRequest("Upload a PDF, JPG or PNG");
    }

    /** Keeps only the file's own name, without folders or control characters, at most 100 characters. */
    public static String safeFileName(String original) {
        if (original == null || original.isBlank()) {
            return "attachment";
        }
        String cleaned = original.replaceAll("[\\p{Cntrl}\"]", "").replace('\\', '/');
        int slash = cleaned.lastIndexOf('/');
        String name = (slash >= 0 ? cleaned.substring(slash + 1) : cleaned).strip();
        if (name.isEmpty()) {
            return "attachment";
        }
        return name.length() > 100 ? name.substring(name.length() - 100) : name;
    }

    private static boolean startsWith(byte[] data, int... prefix) {
        if (data.length < prefix.length) {
            return false;
        }
        for (int i = 0; i < prefix.length; i++) {
            if ((data[i] & 0xFF) != prefix[i]) {
                return false;
            }
        }
        return true;
    }
}
