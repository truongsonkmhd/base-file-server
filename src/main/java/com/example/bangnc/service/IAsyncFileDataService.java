package com.example.bangnc.service;

import com.example.bangnc.dto.FileDataDTO;

import java.io.IOException;
import java.util.UUID;

public interface IAsyncFileDataService {
    void saveFileDataAsync(UUID idFileData, String folderPath, byte[] dataBytesBase64Pdf) throws IOException;
}
