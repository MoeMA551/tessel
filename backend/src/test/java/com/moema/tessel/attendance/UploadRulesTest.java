package com.moema.tessel.attendance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.moema.tessel.common.ApiException;

class UploadRulesTest {

    @Test
    void recognisesPdfPngAndJpegFromTheirFirstBytes() {
        assertThat(UploadRules.checkedContentType("%PDF-1.7 ...".getBytes(StandardCharsets.US_ASCII)))
                .isEqualTo("application/pdf");
        assertThat(UploadRules.checkedContentType(new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10}))
                .isEqualTo("image/png");
        assertThat(UploadRules.checkedContentType(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0}))
                .isEqualTo("image/jpeg");
    }

    @Test
    void refusesOtherFilesEvenIfNamedPdf() {
        assertThatThrownBy(() -> UploadRules.checkedContentType("<script>alert(1)</script>".getBytes()))
                .isInstanceOf(ApiException.class)
                .hasMessage("Upload a PDF, JPG or PNG");
    }

    @Test
    void refusesFilesOverTwoMegabytes() {
        byte[] big = new byte[UploadRules.MAX_BYTES + 1];
        big[0] = '%';
        big[1] = 'P';
        big[2] = 'D';
        big[3] = 'F';
        assertThatThrownBy(() -> UploadRules.checkedContentType(big))
                .hasMessage("The file is larger than 2 MB");
    }

    @Test
    void keepsOnlyTheFileName() {
        assertThat(UploadRules.safeFileName("../../etc/passwd")).isEqualTo("passwd");
        assertThat(UploadRules.safeFileName("C:\\Users\\kenji\\note.pdf")).isEqualTo("note.pdf");
        assertThat(UploadRules.safeFileName("bad\u0000name\".pdf")).isEqualTo("badname.pdf");
        assertThat(UploadRules.safeFileName(null)).isEqualTo("attachment");
        assertThat(UploadRules.safeFileName("folder/")).isEqualTo("attachment");
    }
}
