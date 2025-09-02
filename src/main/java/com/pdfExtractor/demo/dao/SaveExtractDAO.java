
package com.pdfExtractor.demo.dao;

import com.pdfExtractor.demo.dto.ExtractDTO;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SaveExtractDAO {
    int insert(ExtractDTO dto);
}
