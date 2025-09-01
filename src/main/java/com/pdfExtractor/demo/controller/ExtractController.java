package com.pdfExtractor.demo.controller;

import com.pdfExtractor.demo.dto.ExtractDTO;
import com.pdfExtractor.demo.service.ExtractService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/extract")
@RequiredArgsConstructor
public class ExtractController {

    private final ExtractService extractService;

    // PDF 업로드 & 추출 → DTO 7개 항목 JSON 반환
    @PostMapping(value = "/pdfText", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
                                   produces = MediaType.APPLICATION_JSON_VALUE)
    public ExtractDTO extractPdf(@RequestParam("pdfFile") MultipartFile pdfFile) throws Exception {
        return extractService.extractPdf(pdfFile);
    }

}
