package com.taxi.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("settlement_detail")
public class SettlementDetail {
    @TableId(type = IdType.AUTO)
    private Integer detailId;
    private Integer settlementId;
    private Integer orderId;
    private LocalDateTime orderTime;
    private BigDecimal orderFare;
}