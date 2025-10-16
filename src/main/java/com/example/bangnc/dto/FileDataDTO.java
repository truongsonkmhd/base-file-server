package com.example.bangnc.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FileDataDTO {
    private String documentType;
    private String nswCode;
    private String base64Data;
    private String fileName;
    private Boolean isExportToWord;
}

