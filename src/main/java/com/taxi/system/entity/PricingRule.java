package com.taxi.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("pricing_rule")
public class PricingRule {
    @TableId(type = IdType.AUTO)
    private Integer ruleId;
    private String ruleName;
    private BigDecimal baseFare;
    private BigDecimal baseDistance;
    private BigDecimal pricePerKm;
    private BigDecimal pricePerMin;
    private BigDecimal nightSurcharge;
    private BigDecimal driverRate;
    private Integer status;
    private LocalDate effectiveDate;
    private LocalDateTime createTime;
}