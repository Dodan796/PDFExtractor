package com.pdfExtractor.demo.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
public class maincontroller {

    // 1. 인트로 화면 (로그인화면)
       @RequestMapping("/") // intro 추가
       public String home() {
           return "main";
       }
}
