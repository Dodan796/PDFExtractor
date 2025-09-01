package com.pdfExtractor.demo.service;

import com.pdfExtractor.demo.dto.ExtractDTO;
import org.springframework.web.multipart.MultipartFile;

public interface ExtractService {

    ExtractDTO extractPdf(MultipartFile pdfFile) throws Exception;
}
