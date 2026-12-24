package com.qrshare.controller;
import com.qrshare.dto.PublicDtos;
import com.qrshare.service.FileStorageService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
@RestController @RequestMapping("/api/files")
public class FileController {
    private final FileStorageService storage;
    public FileController(FileStorageService storage) { this.storage = storage; }
    @PostMapping(value = "/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public PublicDtos.FileUploadResponse upload(@RequestPart("file") MultipartFile file) { return storage.storeImage(file); }
}
