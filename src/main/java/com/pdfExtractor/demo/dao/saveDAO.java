package com.pdfExtractor.demo.dao;

import jakarta.annotation.Resource;
import org.mybatis.spring.SqlSessionTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Repository("SavePdfInfo")
public class saveDAO {
    @Autowired
    @Resource(name = "sqlSessionTemplate")
    protected SqlSessionTemplate sqlSession;

    @Autowired
    @Resource(name = "sqlSessionTemplateSelect")
    protected SqlSessionTemplate sqlSessionNone;

    public List<Map<String, Object>> insertPdfInfo(Map<String, Object> param) {
        List<Map<String, Object>> ret = null;
        ret = sqlSessionNone.selectList("SavePdfInfo.insertPdfInfo", param);
        return ret;
    }


}
