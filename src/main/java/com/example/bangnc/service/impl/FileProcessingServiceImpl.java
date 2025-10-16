package com.example.bangnc.service.impl;

import com.example.bangnc.model.FileData;
import com.example.bangnc.service.IFileDataService;
import com.example.bangnc.service.IFileProcessingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
@RequiredArgsConstructor
@Slf4j
public class FileProcessingServiceImpl implements IFileProcessingService {

    private final IFileDataService fileDataService;

    @Value("${executor.thread-pool}")
    public int THREAD_POOL;

    public Map<UUID, String> processFiles(List<UUID> ids, Map<UUID, byte[]> fileDataMap) throws InterruptedException, ExecutionException {
        Map<UUID, String> fileNameMap = new ConcurrentHashMap<>();
        Set<UUID> remainingIds = new HashSet<>(ids);

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_POOL);

        while (!remainingIds.isEmpty()) {
            List<CompletableFuture<Void>> futures = new ArrayList<>();

            for (UUID id : remainingIds) {
                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                    try {
                        FileData fileData = fileDataService.getFileDataById(id);

                        String originalFileName = fileData.getOriginalFileName();
                        String wordFileName = originalFileName.replaceAll("(?i)\\.pdf$", ".docx");
                        byte[] fileBytes;

                        if (Boolean.TRUE.equals(fileData.getIsExportToWord())) {
                            System.out.println("zô đã có trên hệ thống");
                            // Đọc file từ đường dẫn nếu đã xuất sang Word
                            Path wordFilePath = Path.of(fileData.getFilePathWord());
                            fileBytes = Files.readAllBytes(wordFilePath);
                        } else {
                            System.out.println("zô chưa có trên hệ thống");
                            // Chuyển đổi PDF sang Word nếu chưa xuất
                            String base64Word = fileDataService.convertPdfToWord(fileDataService.getPdfBase64(id));
                            fileBytes = Base64.getDecoder().decode(base64Word);
                        }

                        // Lưu vào các map
                        fileDataMap.put(id, fileBytes);
                        fileNameMap.put(id, wordFileName);


                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }, executor);

                futures.add(future);
            }

            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            remainingIds.removeIf(id -> fileDataMap.containsKey(id) && fileNameMap.containsKey(id));

            if (!remainingIds.isEmpty()) {
                log.debug("Retrying for remaining IDs: {}", remainingIds);
            }
        }

        executor.shutdown();
        return fileNameMap;
    }

    public byte[] createZipFile(Map<UUID, byte[]> fileDataMap, Map<UUID, String> fileNameMap, List<UUID> ids) throws Exception {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        try (ZipOutputStream zipOut = new ZipOutputStream(bos)) {
            Set<String> addedFileNames = new HashSet<>();

            // Duyệt danh sách ids ngược
            for (int i = ids.size() - 1; i >= 0; i--) {
                UUID id = ids.get(i);
                byte[] fileBytes = fileDataMap.get(id);
                String fileName = fileNameMap.get(id);

                if (fileBytes != null && fileName != null) {
                    String uniqueFileName = getUniqueFileName(addedFileNames, fileName);
                    ZipEntry zipEntry = new ZipEntry(uniqueFileName);
                    zipOut.putNextEntry(zipEntry);
                    zipOut.write(fileBytes);
                    zipOut.closeEntry();

                    addedFileNames.add(uniqueFileName);
                }
            }
        }
        return bos.toByteArray();
    }

    private String getUniqueFileName(Set<String> addedFileNames, String fileName) {
        String uniqueFileName = fileName;
        int count = 1;

        while (addedFileNames.contains(uniqueFileName)) {
            int dotIndex = fileName.lastIndexOf('.');
            String nameWithoutExt = (dotIndex == -1) ? fileName : fileName.substring(0, dotIndex);
            String extension = (dotIndex == -1) ? "" : fileName.substring(dotIndex);

            uniqueFileName = nameWithoutExt + " (" + count + ")" + extension;
            count++;
        }

        return uniqueFileName;
    }


    public String createZipFileBase64(Map<UUID, byte[]> fileDataMap, Map<UUID, String> fileNameMap, List<UUID> ids) throws Exception {
        byte[] zipFileBytes = createZipFile(fileDataMap, fileNameMap, ids);
        return Base64.getEncoder().encodeToString(zipFileBytes);
    }
}
