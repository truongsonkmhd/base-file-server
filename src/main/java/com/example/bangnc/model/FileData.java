package com.example.bangnc.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "file_data")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class FileData implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue()
    @Column(name = "id")
    private UUID id;

    @Column(name = "type")
    private String type;

    @Column(name = "nsw_code")
    private String nswCode;

    // Đường dẫn file trên hệ thống
    @Column(name = "file_path")
    private String filePath;

    // Tên file gốc khi tải lên
    @Column(name = "original_file_name")
    private String originalFileName;

    // Phần mở rộng của file (ví dụ: png, jpg, pdf, docx)
    @Column(name = "file_extension")
    private String fileExtension;

    @Column(name = "is_export_to_word")
    private Boolean isExportToWord;

    // Đường dẫn file trên hệ thống
    @Column(name = "file_path_word")
    private String filePathWord;

    // Tên file gốc khi tải lên
    @Column(name = "original_file_name_word")
    private String originalFileNameWord;
}

