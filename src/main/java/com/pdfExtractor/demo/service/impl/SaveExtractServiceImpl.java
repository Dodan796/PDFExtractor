package com.pdfExtractor.demo.service.impl;


import com.pdfExtractor.demo.dao.SaveExtractDAO;
import com.pdfExtractor.demo.dto.ExtractDTO;
import com.pdfExtractor.demo.service.SaveExtractService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SaveExtractServiceImpl implements SaveExtractService {

    private final SaveExtractDAO saveextractdao;

    @Override
    @Transactional
    public int save(ExtractDTO dto) {
        if (dto.getBrcNo() != null) dto.setBrcNo(dto.getBrcNo().trim());
        if (dto.getCorpName() != null) dto.setCorpName(dto.getCorpName().trim());
        if (dto.getRepName() != null) dto.setRepName(dto.getRepName().trim());
        if (dto.getCorpNo() != null) dto.setCorpNo(dto.getCorpNo().trim());
        if (dto.getHqAddress() != null) dto.setHqAddress(dto.getHqAddress().trim());
        if (dto.getBusiType() != null) dto.setBusiType(dto.getBusiType().trim());
        if (dto.getBusiItem() != null) dto.setBusiItem(dto.getBusiItem().trim());

        return saveextractdao.insert(dto);
    }

}
