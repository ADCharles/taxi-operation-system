package com.taxi.system.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class AuditDTO {
    @NotNull(message = "司机ID不能为空")
    private Integer driverId;

    @NotNull(message = "审核状态不能为空")
    private Integer status; // 1-通过(在职)，3-驳回(审核失败)
}