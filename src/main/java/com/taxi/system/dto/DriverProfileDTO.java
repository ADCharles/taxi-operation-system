package com.taxi.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class DriverProfileDTO {
    @NotNull(message = "用户ID不能为空")
    private Integer userId;

    @NotBlank(message = "真实姓名不能为空")
    private String name;

    @NotBlank(message = "驾驶证号不能为空")
    private String licenseNo;

    @NotBlank(message = "手机号不能为空")
    private String phone;

    @NotBlank(message = "身份证号不能为空")
    private String idCard;

    @NotBlank(message = "请上传身份证照片")
    private String idCardPhoto;

    @NotBlank(message = "请上传驾驶证照片")
    private String licensePhoto;

    // === 新增：车辆信息 ===
    @NotBlank(message = "车牌号不能为空")
    private String plateNo;

    @NotBlank(message = "车型不能为空")
    private String model;

    @NotBlank(message = "车辆颜色不能为空")
    private String color;
}