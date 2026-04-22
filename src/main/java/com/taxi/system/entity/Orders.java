package com.taxi.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("orders")
public class Orders {
    @TableId(type = IdType.AUTO)
    private Integer orderId;
    private String passengerName;
    private String passengerPhone;
    private String pickupLocation;
    private String dropoffLocation;
    private Integer driverId;
    private Integer vehicleId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private BigDecimal distance;
    private Integer duration;
    private BigDecimal fare;
    private Integer status;
    private String remark;
    private LocalDateTime createTime;
}