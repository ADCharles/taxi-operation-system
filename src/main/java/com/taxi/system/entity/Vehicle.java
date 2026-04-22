package com.taxi.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("vehicle")
public class Vehicle {
    @TableId(type = IdType.AUTO)
    private Integer vehicleId;
    private String plateNo;
    private String model;
    private String color;
    private Integer seatCount;
    private Integer driverId;
    private Integer status;
    private LocalDateTime createTime;
}