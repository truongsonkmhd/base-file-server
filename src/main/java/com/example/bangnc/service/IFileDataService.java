package com.example.bangnc.service;

import com.example.bangnc.dto.AddDataRequest;
import com.example.bangnc.dto.FileDataDTO;
import com.example.bangnc.model.FileData;
import org.springframework.core.io.Resource;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

public interface IFileDataService {
    FileData saveStaticFile(FileDataDTO fileDataDTO) throws Exception;

    FileData updateFile(UUID fileId, FileDataDTO fileDataDTO) throws Exception;
    Resource getImageResource(UUID id) throws IOException;
    FileData getFileDataById(UUID id);
    String detectFileType(String base64String);
    boolean moveFileAndSave(UUID fileId) throws IOException;
    String getCombinedPdfBase64(List<UUID> ids) throws IOException;
    String getCombinedZipBase64(List<UUID> ids) throws IOException;
    String getPdfBase64(UUID id) throws IOException;
    String convertPdfToWord(String base64Pdf);
    String getFileAsBase64(UUID id) throws IOException;
    String addDataToSecondTable(AddDataRequest request) throws IOException;
}
