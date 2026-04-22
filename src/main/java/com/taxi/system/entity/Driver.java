package com.taxi.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("driver")
public class Driver {
    @TableId(type = IdType.AUTO)
    private Integer driverId;
    private String name;
    private String licenseNo;
    private String phone;
    private String idCard;
    private Integer status;
    private BigDecimal rating;
    private LocalDate hireDate;
    private Integer userId;
    private LocalDateTime createTime;
    private String idCardPhoto;
    private String licensePhoto;
    private String rejectReason;
}