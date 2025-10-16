package com.example.bangnc.service.impl;

import com.example.bangnc.model.FileData;
import com.example.bangnc.repository.FileDataRepository;
import com.example.bangnc.service.IAsyncFileDataService;
import com.groupdocs.conversion.config.ConversionConfig;
import com.groupdocs.conversion.converter.option.WordsSaveOptions;
import com.groupdocs.conversion.handler.ConversionHandler;
import com.groupdocs.conversion.handler.ConvertedDocument;
import com.groupdocs.foundation.utils.wrapper.stream.GroupDocsOutputStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFHeader;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsyncFileDataServiceImpl implements IAsyncFileDataService {
    private final FileDataRepository fileDataRepository;

    private final String PATH_SEPARATOR = FileSystems.getDefault().getSeparator();

    @Async
    public void saveFileDataAsync(UUID idFileData, String folderPath, byte[] dataBytesBase64Pdf) throws IOException {

        FileData fileData = fileDataRepository.findById(idFileData).orElse(null);

        String originalFileName = fileData.getOriginalFileName();
        String wordFileName = originalFileName.replaceAll("(?i)\\.pdf$", ".docx");
        String base64Word = null;
        base64Word = this.convertPdfToWord(dataBytesBase64Pdf);

        byte[] fileBytes = Base64.getDecoder().decode(base64Word);

        String filePathWord = folderPath + PATH_SEPARATOR + wordFileName;

        // Lưu file vào hệ thống file
        Files.write(Paths.get(filePathWord), fileBytes);

        fileData.setIsExportToWord(true);
        fileData.setFilePathWord(filePathWord);
        fileData.setOriginalFileNameWord(wordFileName);

        fileDataRepository.save(fileData);
    }

    public String convertPdfToWord(byte[] dataBytesBase64Pdf) {
        try {
            try (ByteArrayInputStream pdfInputStream = new ByteArrayInputStream(dataBytesBase64Pdf)) {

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
}
