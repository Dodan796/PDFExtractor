package com.pdfExtractor.demo.controller;

import com.pdfExtractor.demo.dto.ExtractDTO;
import com.pdfExtractor.demo.service.SaveExtractService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/brc")
@RequiredArgsConstructor
public class SaveExtractcontroller {

    private final SaveExtractService saveextractService;

    @PostMapping("/save")
    @ResponseBody
    public ResponseEntity<?> saveExtractPdf(@ModelAttribute ExtractDTO dto) {
        int result = saveextractService.save(dto);
        // JS에서 단순히 ok/text 읽을 수 있게
        if (result == 1) {
            return ResponseEntity.ok("OK");
        } else {
            return ResponseEntity.status(500).body("FAIL");
        }
    }
}
