package com.eproc.storage;

import com.eproc.security.UserPrincipal;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/files")
public class FileController {

    private final FileStorageService fileStorageService;

    public FileController(FileStorageService fileStorageService) {
        this.fileStorageService = fileStorageService;
    }

    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AttachmentSummary> upload(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("entityType") AttachmentEntityType entityType,
            @RequestParam("entityId") Long entityId,
            @RequestPart("file") MultipartFile file) {
        AttachmentSummary summary = fileStorageService.upload(principal, entityType, entityId, file);
        return ResponseEntity.status(HttpStatus.CREATED).body(summary);
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> download(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable("fileId") Long fileId) {
        FileStorageService.DownloadedFile downloaded = fileStorageService.loadForDownload(principal, fileId);
        Attachment attachment = downloaded.attachment();
        MediaType mediaType = MediaType.parseMediaType(attachment.getContentType());
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(attachment.getOriginalFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(downloaded.resource());
    }
}
