package com.example.bangnc.controller;

import com.example.bangnc.dto.AddDataRequest;
import com.example.bangnc.dto.FileDataDTO;
import com.example.bangnc.model.FileData;
import com.example.bangnc.service.IFileDataService;
import com.example.bangnc.service.IFileProcessingService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/files")
public class FileServiceController {

    private final Logger log = LoggerFactory.getLogger(FileServiceController.class);

    @Autowired
    private IFileDataService fileDataService;

    @Autowired
    private IFileProcessingService fileProcessingService;

    @GetMapping("/get")
    public ResponseEntity<?> getImage(@RequestParam(required = false) UUID id) throws IOException {
        log.debug("REST request to getImage(id: {})", id);
        Resource imageResource = fileDataService.getImageResource(id);

        FileData fileData = fileDataService.getFileDataById(id);
        String fileType = fileData.getFileExtension();
        String originalFileName = fileData.getOriginalFileName();

        if (imageResource == null) {
            return ResponseEntity.notFound().build();
        }

        HttpHeaders headers = new HttpHeaders();
        if ("pdf".equalsIgnoreCase(fileType)) {
            headers.setContentType(MediaType.APPLICATION_PDF);
        } else if ("png".equalsIgnoreCase(fileType)) {
            headers.setContentType(MediaType.IMAGE_PNG);
        } else if ("jpeg".equalsIgnoreCase(fileType) || "jpg".equalsIgnoreCase(fileType)) {
            headers.setContentType(MediaType.IMAGE_JPEG);
        } else if ("docx".equalsIgnoreCase(fileType)) {
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
            headers.setContentDispositionFormData("attachment", originalFileName + "." + fileType);
        } else if ("xlsx".equalsIgnoreCase(fileType)) {
            headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            headers.setContentDispositionFormData("attachment", originalFileName + "." + fileType);
        } else {
            return ResponseEntity
                    .status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                    .body("Unsupported file type: " + fileType);
        }

        return ResponseEntity.ok()
                .headers(headers)
                .body(imageResource);
    }


    @PostMapping("/upload")
    public ResponseEntity<FileData> uploadImage(@RequestBody FileDataDTO fileDataDTO) throws Exception {
        log.debug("REST request to uploadImage(fileDataDTO: {})", fileDataDTO);
        FileData fileResponse = fileDataService.saveStaticFile(fileDataDTO);
        return ResponseEntity.ok(fileResponse);
    }

    @PutMapping("/update-file")
    public ResponseEntity<FileData> updateFile(@RequestParam UUID fileId, @RequestBody FileDataDTO fileDataDTO) {
        log.debug("REST request to updateFile(fileDataDTO: {})", fileDataDTO);
        try {
            FileData updatedFile = fileDataService.updateFile(fileId, fileDataDTO);
            return ResponseEntity.ok(updatedFile);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/move")
    public ResponseEntity<String> moveFile(@RequestParam UUID fileId) throws IOException {
        log.debug("REST request to moveFile(fileDataDTO: {})", fileId);
        boolean isDeleted = fileDataService.moveFileAndSave(fileId);
        if (isDeleted) {
            return ResponseEntity.ok("File đã được xóa thành công.");
        } else {
            return ResponseEntity.status(404).body("File không tồn tại hoặc không thể xóa.");
        }
    }

    @GetMapping("/base64")
    public ResponseEntity<?> getFileBase64(@RequestParam(required = false) UUID id) throws IOException {
        log.debug("REST request to getFileBase64(id: {})", id);
        Resource fileResource = fileDataService.getImageResource(id);

        if (fileResource == null) {
            return ResponseEntity.notFound().build();
        }

        try {
            byte[] fileData = fileResource.getInputStream().readAllBytes();
            String base64Data = Base64.getEncoder().encodeToString(fileData);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN); // Đặt kiểu content là text/plain

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(base64Data);

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to read file");
        }
    }

    @PostMapping("/pdf/combined/base64")
    public ResponseEntity<?> getCombinedPdfBase64(@RequestBody List<UUID> ids) {
        log.debug("REST request to getCombinedPdfBase64(ids: {})", ids);
        try {
            String base64Data = fileDataService.getCombinedPdfBase64(ids);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(base64Data);

        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Failed to process files");
        }
    }

    // chuyển file zip về base64 của word
    @PostMapping("/word/combined/zip")
    public ResponseEntity<String> getCombinedWordZipBase64(@RequestBody List<UUID> ids) {
        log.debug("REST request to getCombinedWordZipBase64(ids: {})", ids);
        try {
            Map<UUID, byte[]> fileDataMap = new ConcurrentHashMap<>();
            Map<UUID, String> fileNameMap = fileProcessingService.processFiles(ids, fileDataMap);

            String zipBase64 = fileProcessingService.createZipFileBase64(fileDataMap, fileNameMap, ids);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.TEXT_PLAIN);

            return ResponseEntity.ok()
                    .headers(headers)
                    .body(zipBase64);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body("Lỗi khi tạo file ZIP: " + e.getMessage());
        }
    }

    // chuyển file zip về base64 của pdf
    @PostMapping("/pdf/combined/zip")
    public ResponseEntity<String> getCombinedPdfZipBase64(@RequestBody List<UUID> ids) throws IOException {
        log.debug("REST request to getCombinedPdfZipBase64(ids: {})", ids);
        String zipBase64 = fileDataService.getCombinedZipBase64(ids);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);

        return ResponseEntity.ok()
                .headers(headers)
                .body(zipBase64);

    }

    //tải về file zip
    @PostMapping("/word/combined-download/zip")
    public ResponseEntity<Boolean> getCombinedDownloadWordZip(@RequestBody List<UUID> ids) {
        log.debug("REST request to getCombinedDownloadWordZip(ids: {})", ids);
        try {
            Map<UUID, byte[]> fileDataMap = new ConcurrentHashMap<>();
            Map<UUID, String> fileNameMap = fileProcessingService.processFiles(ids, fileDataMap);

            if (fileDataMap.isEmpty()) {
                return ResponseEntity.ok(false);
            }

            byte[] zipFileBytes = fileProcessingService.createZipFile(fileDataMap, fileNameMap, ids);

            if (zipFileBytes.length > 0) {
                return ResponseEntity.ok(true);
            } else {
                return ResponseEntity.ok(false);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                    .body(false);
        }
    }

    @GetMapping("/base64-file")
    public ResponseEntity<String> getFIle(@RequestParam UUID fileId) throws IOException {
        log.debug("REST request to getFIle(fileId: {})", fileId);
        return ResponseEntity.ok(fileDataService.getFileAsBase64(fileId));
    }

    @PostMapping("/find-word-bca")
    public String addDataToFirstTable(@RequestBody AddDataRequest request) {
        try {
            String base64 = fileDataService.addDataToSecondTable(request);
            return base64;
        } catch (IOException e) {
            return "Đã xảy ra lỗi: " + e.getMessage();
        }
    }
}
