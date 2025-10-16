package com.example.bangnc.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "delete_file")
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class DeletedFile {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue()
    @Column(name = "id")
    private UUID id;

    @Column(name = "type")
    private String type;

    @Column(name = "nsw_code")
    private String nswCode;

    private Instant deletedTime;

    // Đường dẫn file trên hệ thống
    @Column(name = "file_path")
    private String filePath;

    // Tên file gốc khi tải lên
    @Column(name = "original_file_name")
    private String originalFileName;

    // Phần mở rộng của file (ví dụ: png, jpg, pdf, docx)
    @Column(name = "file_extension")
    private String fileExtension;
}
