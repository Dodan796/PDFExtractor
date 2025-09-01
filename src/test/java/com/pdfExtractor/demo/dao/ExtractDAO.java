package com.pdfExtractor.demo.dao;

import com.pdfExtractor.demo.dto.ExtractDTO;

public interface ExtractDAO {
    void insertExtract(ExtractDTO dto);
    ExtractDTO findByBrcNo(String brcNo);
}
