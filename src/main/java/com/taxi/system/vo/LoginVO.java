package com.taxi.system.vo;

import lombok.Data;

@Data
public class LoginVO {
    private Integer userId;
    private String username;
    private String realName;
    private String roleCode;
    private String type;
}