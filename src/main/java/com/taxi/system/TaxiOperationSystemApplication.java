package com.taxi.system;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.taxi.system.mapper") // 增加这一行，告诉 MyBatis-Plus 扫描哪个包下的 Mapper 接口
public class TaxiOperationSystemApplication {

    public static void main(String[] args) {
        SpringApplication.run(TaxiOperationSystemApplication.class, args);
    }

}