package com.example.bangnc.service;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

public interface IFileProcessingService {
    Map<UUID, String> processFiles(List<UUID> ids, Map<UUID, byte[]> fileDataMap) throws InterruptedException, ExecutionException;
    byte[] createZipFile(Map<UUID, byte[]> fileDataMap, Map<UUID, String> fileNameMap, List<UUID> ids) throws Exception;
    String createZipFileBase64(Map<UUID, byte[]> fileDataMap, Map<UUID, String> fileNameMap, List<UUID> ids) throws Exception;

}
