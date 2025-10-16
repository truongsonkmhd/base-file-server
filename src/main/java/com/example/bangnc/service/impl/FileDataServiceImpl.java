package com.example.bangnc.service.impl;

import com.example.bangnc.dto.AddDataRequest;
import com.example.bangnc.dto.FileDataDTO;
import com.example.bangnc.model.DeletedFile;
import com.example.bangnc.model.FileData;
import com.example.bangnc.repository.DeletedFileRepository;
import com.example.bangnc.repository.FileDataRepository;
import com.example.bangnc.service.IAsyncFileDataService;
import com.example.bangnc.service.IFileDataService;
import com.groupdocs.conversion.config.ConversionConfig;
import com.groupdocs.conversion.converter.option.WordsSaveOptions;
import com.groupdocs.conversion.handler.ConversionHandler;
import com.groupdocs.conversion.handler.ConvertedDocument;
import com.groupdocs.foundation.utils.wrapper.stream.GroupDocsOutputStream;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.poi.xwpf.usermodel.*;
import org.docx4j.openpackaging.exceptions.Docx4JException;
import org.docx4j.openpackaging.exceptions.InvalidFormatException;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.*;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

@Service
public class FileDataServiceImpl implements IFileDataService {

    @Value("${application.file-upload.storage.root-path}")
    private String ROOT_STATIC_PATH;

    @Value("${application.file-upload.storage.move-path}")
    private String MOVE_STATIC_PATH;

    @Value("${application.file.templates.file-path}")
    private String FIND_BCA;

    @Value("${application.file-upload.storage.day-to-keep-deleted-files}")
    private String DAYS_TO_KEEP_DELETED_FILES;

    @Value("${file.max-size}")
    private long MAX_FILE_SIZE;

    @Autowired
    private FileDataRepository fileDataRepository;

    @Autowired
    private DeletedFileRepository deletedFileRepository;

    @Autowired
    private IAsyncFileDataService asyncFileDataService;

    private final String PATH_SEPARATOR = FileSystems.getDefault().getSeparator();

    @Override
    public FileData saveStaticFile(FileDataDTO fileDataDTO) throws Exception {

        String fileExtension = detectFileType(fileDataDTO.getBase64Data());

        if (fileExtension.equalsIgnoreCase("zip") ||
                fileExtension.equalsIgnoreCase("exe") ||
                fileExtension.equalsIgnoreCase("raz")) {
            throw new IllegalArgumentException("Cannot download ZIP, RAZ or EXE files.");
        }

        byte[] dataBytes = Base64.getDecoder().decode(fileDataDTO.getBase64Data());

        long kichThuocMax = MAX_FILE_SIZE * 1024 * 1024;

        // Kiểm tra kích thước file
        if (dataBytes.length > kichThuocMax) {
            throw new IllegalArgumentException("File size exceeds the maximum allowed size of 10MB.");
        }

        // Tạo thư mục nếu chưa tồn tại
        String folderPath = ROOT_STATIC_PATH + PATH_SEPARATOR + fileDataDTO.getDocumentType() + PATH_SEPARATOR + fileDataDTO.getNswCode();
        File folder = new File(folderPath);

        if (!folder.exists()) {
            folder.mkdirs();
        }

        // Tạo tên file duy nhất
        String uniqueFileName = UUID.randomUUID().toString() + "." + fileExtension;
        String filePath = folderPath + PATH_SEPARATOR + uniqueFileName;

        // Lưu file vào hệ thống file
        try {
            Files.write(Paths.get(filePath), dataBytes);
        } catch (IOException e) {
            throw new Exception("Lỗi khi ghi dữ liệu vào tệp: " + e.getMessage(), e);
        }

        // Tạo đối tượng FileData và lưu vào cơ sở dữ liệu
        FileData fileData = new FileData();
        fileData.setType(fileDataDTO.getDocumentType());
        fileData.setNswCode(fileDataDTO.getNswCode());
        fileData.setFilePath(filePath);
        fileData.setOriginalFileName(fileDataDTO.getFileName());
        fileData.setFileExtension(fileExtension);
        fileDataRepository.save(fileData);

        //chạy bất đồng bộ sau khi lưu file pdf thì chạy luồng phụ lưu file word
        if (fileDataDTO.getIsExportToWord() != null && fileDataDTO.getIsExportToWord()){
            asyncFileDataService.saveFileDataAsync(fileData.getId(), folderPath, dataBytes);
        }
        return fileData;
    }

    @Override
    public Resource getImageResource(UUID id) throws IOException {
        if (id == null) {
            throw new IllegalArgumentException("Id must not be null.");
        }

        FileData fileData = getFileDataById(id);

        if (fileData == null) {
            throw new FileNotFoundException("File not found for Id: " + id);
        }

        String path = fileData.getFilePath();

        // Đọc dữ liệu từ đường dẫn
        byte[] imageBytes = Files.readAllBytes(Paths.get(path));
        ByteArrayResource resource = new ByteArrayResource(imageBytes);

        return resource;
    }

    public boolean moveFileAndSave(UUID fileId) throws IOException {
        FileData fileData = fileDataRepository.findById(fileId).orElse(null);
        if (fileData != null) {
            Path sourcePath = Paths.get(fileData.getFilePath());

            String sourceRoot = sourcePath.getRoot().toString();
            System.out.println("Source file is stored in drive: " + sourceRoot);

            Path targetDirectory = Paths.get(MOVE_STATIC_PATH, fileData.getType());
            Files.createDirectories(targetDirectory);

            Path targetPath = targetDirectory.resolve(sourcePath.getFileName());

            Files.move(sourcePath, targetPath, StandardCopyOption.REPLACE_EXISTING);

            String folderPath = MOVE_STATIC_PATH + PATH_SEPARATOR + fileData.getType() + PATH_SEPARATOR + fileData.getNswCode();
            File folder = new File(folderPath);

            if (!folder.exists()) {
                folder.mkdirs();
            }

            String fileName = sourcePath.getFileName().toString();
            String filePath = folderPath + PATH_SEPARATOR + fileName;

            DeletedFile deletedFile = new DeletedFile();
            deletedFile.setType(fileData.getType());
            deletedFile.setNswCode(fileData.getNswCode());
            deletedFile.setDeletedTime(Instant.now());
            deletedFile.setFilePath(filePath);
            deletedFile.setOriginalFileName(fileData.getOriginalFileName());
            deletedFile.setFileExtension(fileData.getFileExtension());
            deletedFileRepository.save(deletedFile);

            fileDataRepository.delete(fileData);

            return true;

        }
        return false;
    }


    public FileData updateFile(UUID fileId, FileDataDTO fileDataDTO) throws Exception {
        FileData existingFileData = fileDataRepository.findById(fileId).orElseThrow(() -> new FileNotFoundException("File not found with id: " + fileId));

        deleteFile(existingFileData.getFilePath());

        if (existingFileData.getIsExportToWord() != null && existingFileData.getIsExportToWord()){
            deleteFile(existingFileData.getFilePathWord());
        }

        String fileExtension = detectFileType(fileDataDTO.getBase64Data());
        byte[] dataBytes = Base64.getDecoder().decode(fileDataDTO.getBase64Data());

        String folderPath = ROOT_STATIC_PATH + PATH_SEPARATOR + fileDataDTO.getDocumentType() + PATH_SEPARATOR + fileDataDTO.getNswCode();
        File folder = new File(folderPath);

        if (!folder.exists()) {
            folder.mkdirs();
        }

        String uniqueFileName = UUID.randomUUID().toString() + "." + fileExtension;
        String filePath = folderPath + PATH_SEPARATOR + uniqueFileName;

        try {
            Files.write(Paths.get(filePath), dataBytes);
        } catch (IOException e) {
            throw new Exception("Error writing data to file: " + e.getMessage(), e);
        }

        existingFileData.setType(fileDataDTO.getDocumentType());
        existingFileData.setNswCode(fileDataDTO.getNswCode());
        existingFileData.setFilePath(filePath);
        existingFileData.setOriginalFileName(fileDataDTO.getFileName());
        existingFileData.setFileExtension(fileExtension);

        fileDataRepository.save(existingFileData);

        //chạy bất đồng bộ sau khi lưu file pdf thì chạy luồng phụ lưu file word
        if (fileDataDTO.getIsExportToWord() != null && fileDataDTO.getIsExportToWord()){
            asyncFileDataService.saveFileDataAsync(existingFileData.getId(), folderPath, dataBytes);
        }

        return existingFileData;
    }


    @Scheduled(cron = "0 28 10 * * *")
    public void deleteOldDeletedFiles() {
        Instant limitDate = Instant.now().minus(Long.parseLong(DAYS_TO_KEEP_DELETED_FILES), ChronoUnit.DAYS);

        List<DeletedFile> filesToDelete = deletedFileRepository.findByDeletedTimeBefore(limitDate);

        for (DeletedFile file : filesToDelete) {
            if (deleteFile(file.getFilePath())) {
                deletedFileRepository.delete(file);
            }
        }
    }

    private boolean deleteFile(String filePath) {
        File file = new File(filePath);
        if (file.exists()) {
            return file.delete();
        } else {
            System.out.println("File không tồn tại: " + filePath);
            return false;
        }
    }

    @Override
    public FileData getFileDataById(UUID id) {
        return fileDataRepository.findById(id).orElse(null);
    }

    public String detectFileType(String base64String) {
        byte[] data = Base64.getDecoder().decode(base64String);

        if (startsWith(data, "FF D8")) {
            return "jpg";
        } else if (startsWith(data, "89 50 4E 47 0D 0A 1A 0A")) {
            return "png";
        } else if (startsWith(data, "47 49 46 38")) {
            return "gif";
        } else if (startsWith(data, "25 50 44 46")) {
            return "pdf";
        } else if (startsWith(data, "50 4B 03 04") || startsWith(data, "50 4B 05 06") || startsWith(data, "50 4B 07 08")) {
            if (contains(data, "word/document.xml")) {
                return "docx";
            } else if (contains(data, "xl/workbook.xml")) {
                return "xlsx";
            }
            return "zip";
        } else if (startsWith(data, "52 41 5A 0D 0A 1A 0A")) {
            return "raz";
        }

        return "Unknown";
    }

    private boolean startsWith(byte[] data, String hex) {
        String[] hexArray = hex.split(" ");
        byte[] target = new byte[hexArray.length];
        for (int i = 0; i < hexArray.length; i++) {
            target[i] = (byte) Integer.parseInt(hexArray[i], 16);
        }
        if (data.length < target.length) return false;
        for (int i = 0; i < target.length; i++) {
            if (data[i] != target[i]) {
                return false;
            }
        }
        return true;
    }

    private boolean contains(byte[] data, String text) {
        try {
            String content = new String(data, StandardCharsets.UTF_8);
            return content.contains(text);
        } catch (Exception e) {
            return false;
        }
    }


    public String getCombinedPdfBase64(List<UUID> ids) throws IOException {
        List<FileData> fileDataList = fileDataRepository.findByIdInAndFileExtension(ids, "pdf");

        PDFMergerUtility pdfMerger = new PDFMergerUtility();

        for (int i = fileDataList.size() - 1; i >= 0; i--) {
            FileData fileData = fileDataList.get(i);
            Resource fileResource = getImageResource(fileData.getId());
            if (fileResource != null) {
                try (ByteArrayInputStream pdfStream = new ByteArrayInputStream(fileResource.getInputStream().readAllBytes())) {
                    pdfMerger.addSource(pdfStream);
                }
            }
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        pdfMerger.setDestinationStream(outputStream);
        pdfMerger.mergeDocuments(null);

        byte[] combinedPdfData = outputStream.toByteArray();

        return Base64.getEncoder().encodeToString(combinedPdfData);
    }

    public String getCombinedZipBase64(List<UUID> ids) throws IOException {
        List<FileData> fileDataList = fileDataRepository.findByIdInAndFileExtension(ids, "pdf");
        fileDataList.sort(Comparator.comparing(fileData -> ids.indexOf(fileData.getId())));

        ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
        try (ZipOutputStream zipOutputStream = new ZipOutputStream(byteArrayOutputStream)) {
            for (int i = fileDataList.size() - 1; i >= 0; i--) {
                FileData fileData = fileDataList.get(i);
                Resource fileResource = getImageResource(fileData.getId());
                if (fileResource != null) {
                    ZipEntry zipEntry = new ZipEntry(fileData.getOriginalFileName());
                    zipOutputStream.putNextEntry(zipEntry);
                    byte[] pdfBytes = fileResource.getInputStream().readAllBytes();
                    zipOutputStream.write(pdfBytes);
                    zipOutputStream.closeEntry();
                }
            }
        }

        byte[] zipBytes = byteArrayOutputStream.toByteArray();
        return Base64.getEncoder().encodeToString(zipBytes);
    }

    public String getPdfBase64(UUID id) throws IOException {
        FileData fileData = fileDataRepository.findByIdAndFileExtension(id, "pdf");

        if (fileData == null) {
            throw new FileNotFoundException("File with ID " + id + " not found.");
        }

        PDFMergerUtility pdfMerger = new PDFMergerUtility();

        Resource fileResource = getImageResource(fileData.getId());
        if (fileResource != null) {
            try (ByteArrayInputStream pdfStream = new ByteArrayInputStream(fileResource.getInputStream().readAllBytes())) {
                pdfMerger.addSource(pdfStream);
            }
        }

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        pdfMerger.setDestinationStream(outputStream);
        pdfMerger.mergeDocuments(null);

        byte[] combinedPdfData = outputStream.toByteArray();

        return Base64.getEncoder().encodeToString(combinedPdfData);
    }

    public String convertPdfToWord(String base64Pdf) {
        try {
            byte[] pdfBytes = Base64.getDecoder().decode(base64Pdf);

            try (ByteArrayInputStream pdfInputStream = new ByteArrayInputStream(pdfBytes)) {

                ConversionConfig conversionConfig = new ConversionConfig();
                conversionConfig.setStoragePath("");

                ConversionHandler conversionHandler = new ConversionHandler(conversionConfig);
                WordsSaveOptions saveOptions = new WordsSaveOptions();

                ConvertedDocument convertedDocument = conversionHandler.convert(pdfInputStream, saveOptions);

                try (ByteArrayOutputStream wordOutputStream = new ByteArrayOutputStream()) {
                    convertedDocument.save(new GroupDocsOutputStream(wordOutputStream));
                    wordOutputStream.flush();

                    byte[] wordBytes = wordOutputStream.toByteArray();
                    return Base64.getEncoder().encodeToString(removeUnwantedText(wordBytes));
                }
            }
        } catch (IOException e) {
            System.err.println("Lỗi khi thao tác với tệp: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            System.err.println("Lỗi khi chuyển đổi: " + e.getMessage());
            e.printStackTrace();
        }

        return null;
    }

    public byte[] removeUnwantedText(byte[] wordBytes) throws IOException {
        try (ByteArrayInputStream fis = new ByteArrayInputStream(wordBytes);
             XWPFDocument document = new XWPFDocument(fis)) {

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                for (XWPFRun run : paragraph.getRuns()) {
                    String text = run.getText(0);
                    if (text != null) {
                        text = text.replace("Evaluation Only. Created with Aspose.Pdf. Copyright 2002-2017 Aspose Pty Ltd.", "");
                        text = text.replace("Evaluation Only. Created with Aspose.Words. Copyright 2003-2017 Aspose Pty Ltd.", "");
                        run.setText(text, 0);
                    }
                }
            }

            for (XWPFHeader header : document.getHeaderList()) {
                for (XWPFParagraph paragraph : header.getParagraphs()) {
                    paragraph.removeRun(0);
                }
            }

            try (ByteArrayOutputStream fos = new ByteArrayOutputStream()) {
                document.write(fos);
                return fos.toByteArray();
            }
        }
    }

    public String getFileAsBase64(UUID id) throws IOException {
        FileData fileData = getFileDataById(id);
        String filePath = fileData.getFilePath();
        File file = new File(filePath);
        if (!file.exists()) {
            throw new IOException("File not found: " + filePath);
        }
        byte[] fileContent = Files.readAllBytes(file.toPath());
        return Base64.getEncoder().encodeToString(fileContent);
    }

    public String addDataToSecondTable(AddDataRequest request) throws IOException {

        String filePath = FIND_BCA + PATH_SEPARATOR + "MẪU CV TB DANH SÁCH HỒ SƠ ĐÃ CẤP PHÉP.docx";

        try (XWPFDocument document = new XWPFDocument(new FileInputStream(filePath))) {

            LocalDate currentDate = LocalDate.now();
            String day = String.format("%02d", currentDate.getDayOfMonth());
            String month = String.format("%02d", currentDate.getMonthValue());
            String year = String.valueOf(currentDate.getYear());
            String yearSuffix = String.valueOf(LocalDate.now().getYear()).substring(2);

            int dayCounter = 0;

            for (XWPFParagraph paragraph : document.getParagraphs()) {
                for (XWPFRun run : paragraph.getRuns()) {
                    String text = run.getText(0);
                    System.out.println(" text : " + text);
                    if (text != null) {
                        text = text.replaceAll("Hà Nội, ngày\\s+tháng\\s+năm", "Hà Nội, ngày " + request.getDay1() + " tháng " + request.getMonth1() + " năm " + request.getYear1());

                        if (text.contains(".../.../...")) {

                            dayCounter++;

                            if (dayCounter == 1) {
                                text = text.replaceFirst("\\.\\.\\./\\.\\.\\./\\.\\.\\.", request.getDay1() + "/" + request.getMonth1() + "/" + request.getYear1());
                            } else if (dayCounter == 2) {
                                text = text.replaceFirst("\\.\\.\\./\\.\\.\\./\\.\\.\\.", request.getDay2() + "/" + request.getMonth2() + "/" + request.getYear2());
                            }

                            if (text.endsWith(".")) {
                                text = text.substring(0, text.length() - 1);
                            }
                        }

                        text = text.replace("congVanSo", request.getDocumentNumber());
                        text = text.replace("ngay", day);
                        text = text.replace("thang", month);
                        text = text.replace("nam", year);
                        text = text.replace("soCuoiNam", yearSuffix);

                        run.setText(text, 0);
                    }
                }
            }


            // Cập nhật bảng đầu tiên
            if (document.getTables().size() < 3) {
                throw new IOException("Không tìm thấy bảng thứ hai trong tài liệu.");
            }

            XWPFTable firstTable = document.getTables().get(0);
            XWPFTableRow row1 = firstTable.getRow(1);
            if (row1 != null) {
                XWPFTableCell cell = row1.getCell(0);
                if (cell != null) {
                    cell.removeParagraph(0);
                    XWPFParagraph newParagraph = cell.addParagraph();
                    newParagraph.setAlignment(ParagraphAlignment.CENTER);
                    XWPFRun run = newParagraph.createRun();

                    run.setText("Số: " + request.getDocumentNumber() + "/TBGPTC-HC/" + yearSuffix, 0);
                    run.setFontSize(13);
                }
            }
            if (row1 != null) {
                XWPFTableCell cell = row1.getCell(1);
                if (cell != null) {
                    cell.removeParagraph(0);
                    XWPFParagraph newParagraph = cell.addParagraph();
                    newParagraph.setAlignment(ParagraphAlignment.CENTER);
                    XWPFRun run = newParagraph.createRun();
                    String dateText = "Hà Nội, ngày " + day + " tháng " + month + " năm " + year;
                    run.setText(dateText, 0);
                    run.setFontSize(13);
                    run.setItalic(true);
                }
            }

            // Cập nhật bảng thứ hai
            XWPFTable twoTable = document.getTables().get(1);
            for (XWPFTableRow row : twoTable.getRows()) {
                if (row.getTableCells().size() > 1) {
                    XWPFTableCell cell = row.getCell(1);
                    for (int i = cell.getParagraphs().size() - 1; i >= 0; i--) {
                        cell.removeParagraph(i);
                    }
                    XWPFParagraph newParagraph1 = cell.addParagraph();
                    newParagraph1.setAlignment(ParagraphAlignment.CENTER);
                    XWPFRun run1 = newParagraph1.createRun();
                    run1.setText(
                            request.getQuyenHanKy() != null
                                    ? request.getQuyenHanKy().toUpperCase()
                                    : "",
                            0
                    );
                    run1.setBold(true);
                    run1.setFontSize(13);

                    XWPFParagraph newParagraph2 = cell.addParagraph();
                    newParagraph2.setAlignment(ParagraphAlignment.CENTER);
                    XWPFRun run2 = newParagraph2.createRun();
                    run2.setText(
                            request.getTextRank() != null
                                    ? request.getTextRank().toUpperCase()
                                    : "",
                            0
                    );
                    run2.setBold(true);
                    run2.setFontSize(13);

                    XWPFParagraph newParagraph3 = cell.addParagraph();
                    newParagraph3.setAlignment(ParagraphAlignment.CENTER);
                    newParagraph3.setSpacingBefore(1200);
                    XWPFRun run3 = newParagraph3.createRun();
                    run3.setText(
                            request.getUserKy() != null
                                    ? request.getUserKy()
                                    : "",
                            0
                    );
                    run3.setFontSize(14);
                    run3.setBold(true);
                }
            }

            // Cập nhật bảng thứ ba
            XWPFTable table1 = document.getTables().get(2);
            String[][] data1 = request.getData1();
            for (int i = 0; i < data1.length; i++) {
                XWPFTableRow row;
                int rowIndex = i + 1;
                if (rowIndex < table1.getRows().size()) {
                    row = table1.getRow(rowIndex);
                } else {
                    row = table1.createRow();
                }
                for (int j = 0; j < data1[i].length; j++) {
                    XWPFTableCell cell;
                    if (j < row.getTableCells().size()) {
                        cell = row.getCell(j);
                    } else {
                        cell = row.createCell();
                    }

                    XWPFParagraph paragraph;
                    if (cell.getParagraphs().isEmpty()) {
                        paragraph = cell.addParagraph();
                    } else {
                        paragraph = cell.getParagraphs().get(0);
                    }

                    paragraph.setAlignment(ParagraphAlignment.CENTER);
                    paragraph.setSpacingBefore(200);
                    paragraph.setSpacingAfter(200);

                    XWPFRun run = paragraph.createRun();
                    run.setText(data1[i][j]);
                    run.setFontSize(14);
                }
            }

            // Cập nhật bảng thứ tư
            XWPFTable table2 = document.getTables().get(3);
            String[][] data2 = request.getData2();
            for (int i = 0; i < data2.length; i++) {
                XWPFTableRow row;
                int rowIndex = i + 1;
                if (rowIndex < table2.getRows().size()) {
                    row = table2.getRow(rowIndex);
                } else {
                    row = table2.createRow();
                }
                for (int j = 0; j < data2[i].length; j++) {
                    XWPFTableCell cell;
                    if (j < row.getTableCells().size()) {
                        cell = row.getCell(j);
                    } else {
                        cell = row.createCell();
                    }

                    XWPFParagraph paragraph;
                    if (cell.getParagraphs().isEmpty()) {
                        paragraph = cell.addParagraph();
                    } else {
                        paragraph = cell.getParagraphs().get(0);
                    }

                    paragraph.setAlignment(ParagraphAlignment.CENTER);
                    paragraph.setSpacingBefore(200);
                    paragraph.setSpacingAfter(200);

                    XWPFRun run = paragraph.createRun();
                    run.setText(data2[i][j]);
                    run.setFontSize(14);
                }
            }

            try (ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream()) {
                document.write(byteArrayOutputStream);
                String base64 = Base64.getEncoder().encodeToString(byteArrayOutputStream.toByteArray());
                return base64;
            }
        }
    }
}
