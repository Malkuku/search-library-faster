package com.kat.system.ingest;

import com.kat.system.persistence.IngestPersistence;
import com.kat.system.persistence.InitialIngestCommand;
import com.kat.system.storage.LocalPdfStorage;
import com.kat.system.storage.SourceFileKind;
import com.kat.system.storage.StoredSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class DocumentIngestServiceTest {

    private static final String DOCX_MEDIA_TYPE =
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document";

    @Test
    void createsDocxSourceAssetCommandWithStoredHashAndJob() {
        LocalPdfStorage storage = mock(LocalPdfStorage.class);
        IngestPersistence persistence = mock(IngestPersistence.class);
        DocumentIngestService service = new DocumentIngestService(storage, persistence);
        MockMultipartFile file = new MockMultipartFile("file", "合同.docx", DOCX_MEDIA_TYPE,
                "docx bytes".getBytes(StandardCharsets.UTF_8));
        StoredSource stored = new StoredSource("documents/doc/versions/ver/source.docx",
                ProcessingIdentity.sha256("docx bytes".getBytes(StandardCharsets.UTF_8)), file.getSize());
        when(storage.store(any(), any(), eq(SourceFileKind.DOCX), eq("合同.docx"), eq(DOCX_MEDIA_TYPE),
                eq(file.getSize()), any(InputStream.class))).thenReturn(stored);

        InitialIngestResponse response = service.createInitial(" 合同 ", file);

        ArgumentCaptor<InitialIngestCommand> command = ArgumentCaptor.forClass(InitialIngestCommand.class);
        verify(persistence).createInitial(command.capture());
        assertThat(response.documentId()).isEqualTo(command.getValue().documentId());
        assertThat(response.versionId()).isEqualTo(command.getValue().versionId());
        assertThat(response.jobId()).isEqualTo(command.getValue().jobId());
        assertThat(command.getValue().title()).isEqualTo("合同");
        assertThat(command.getValue().sourceType()).isEqualTo("DOCX");
        assertThat(command.getValue().mediaType()).isEqualTo(DOCX_MEDIA_TYPE);
        assertThat(command.getValue().storageKey()).isEqualTo(stored.storageKey());
        assertThat(command.getValue().sourceContent()).isNull();
        assertThat(command.getValue().sourceContentHash()).isEqualTo(stored.sha256());
        assertThat(command.getValue().originalFilename()).isEqualTo("合同.docx");
        assertThat(command.getValue().byteSize()).isEqualTo(file.getSize());
    }

    @Test
    void createsRichTextSourceAssetCommandWithUtf8HashAndContent() {
        LocalPdfStorage storage = mock(LocalPdfStorage.class);
        IngestPersistence persistence = mock(IngestPersistence.class);
        DocumentIngestService service = new DocumentIngestService(storage, persistence);

        InitialIngestResponse response = service.createInitialRichText(
                new RichTextCreateRequest(" 标题 ", "markdown", "# 标题\n\n正文"));

        ArgumentCaptor<InitialIngestCommand> command = ArgumentCaptor.forClass(InitialIngestCommand.class);
        verify(persistence).createInitial(command.capture());
        assertThat(response.documentId()).isEqualTo(command.getValue().documentId());
        assertThat(command.getValue().title()).isEqualTo("标题");
        assertThat(command.getValue().sourceType()).isEqualTo("RICH_TEXT");
        assertThat(command.getValue().mediaType()).isEqualTo("text/markdown");
        assertThat(command.getValue().storageKey()).isNull();
        assertThat(command.getValue().sourceContent()).isEqualTo("# 标题\n\n正文");
        assertThat(command.getValue().sourceContentHash()).isEqualTo(
                ProcessingIdentity.sha256("# 标题\n\n正文".getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    void rejectsBlankRichTextSynchronously() {
        DocumentIngestService service = new DocumentIngestService(
                mock(LocalPdfStorage.class), mock(IngestPersistence.class));

        assertThatThrownBy(() -> service.createInitialRichText(
                new RichTextCreateRequest("标题", "HTML", "   \n")))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_RICH_TEXT));
    }

    @Test
    void rejectsInvalidRichTextFormatSynchronously() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        DocumentIngestService service = new DocumentIngestService(mock(LocalPdfStorage.class), persistence);

        assertThatThrownBy(() -> service.createInitialRichText(
                new RichTextCreateRequest("标题", "JSON", "正文")))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_RICH_TEXT));
        verifyNoInteractions(persistence);
    }

    @Test
    void rejectsRichTextLargerThanTenUtf8MegabytesSynchronously() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        DocumentIngestService service = new DocumentIngestService(mock(LocalPdfStorage.class), persistence);
        String oversized = "a".repeat(10 * 1024 * 1024 + 1);

        assertThatThrownBy(() -> service.createInitialRichText(
                new RichTextCreateRequest("标题", "MARKDOWN", oversized)))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.FILE_TOO_LARGE));
        verifyNoInteractions(persistence);
    }

    @Test
    void rejectsFileWithOversizedTitleEmptyBodyOrUnsupportedMimeSynchronously() {
        IngestPersistence persistence = mock(IngestPersistence.class);
        DocumentIngestService service = new DocumentIngestService(mock(LocalPdfStorage.class), persistence);
        MockMultipartFile emptyDocx = new MockMultipartFile("file", "empty.docx", DOCX_MEDIA_TYPE, new byte[0]);
        MockMultipartFile wrongMime = new MockMultipartFile("file", "合同.docx", "application/octet-stream",
                "docx bytes".getBytes(StandardCharsets.UTF_8));

        assertThatThrownBy(() -> service.createInitial("x".repeat(501), wrongMime))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_PDF));
        assertThatThrownBy(() -> service.createInitial("标题", emptyDocx))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_PDF));
        assertThatThrownBy(() -> service.createInitial("标题", wrongMime))
                .isInstanceOfSatisfying(IngestException.class,
                        exception -> assertThat(exception.errorCode()).isEqualTo(IngestErrorCode.INVALID_PDF));
        verifyNoInteractions(persistence);
    }
}
