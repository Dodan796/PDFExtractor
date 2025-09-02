package com.pdfExtractor.demo.dto;

import java.util.regex.Matcher;

public class ExtractDTO {
    private String brcNo;           //등록번호
    private String corpName;        //법인명
    private String repName;         //대표자
    private String corpNo;          //법인등록번호
    private String hqAddress;       //본점소재지
    private String busiType;        //업태
    private String busiItem;        //종목


    public String getBrcNo() {
        return brcNo;
    }

    public void setBrcNo(String brcNo) {
        this.brcNo = brcNo;
    }

    public String getCorpName() {
        return corpName;
    }

    public void setCorpName(String corpName) {
        this.corpName = corpName;
    }

    public String getRepName() {
        return repName;
    }

    public void setRepName(String repName) {
        this.repName = repName;
    }

    public String getCorpNo() {
        return corpNo;
    }

    public void setCorpNo(String corpNo) {
        this.corpNo = corpNo;
    }

    public String getHqAddress() {
        return hqAddress;
    }

    public void setHqAddress(String hqAddress) {
        this.hqAddress = hqAddress;
    }

    public String getBusiType() {
        return busiType;
    }

    public void setBusiType(String busiType) {
        this.busiType = busiType;
    }

    public String getBusiItem() {
        return busiItem;
    }

    public void setBusiItem(String busiItem) {
        this.busiItem = busiItem;
    }

}
