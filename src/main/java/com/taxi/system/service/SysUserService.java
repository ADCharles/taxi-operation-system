package com.taxi.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taxi.system.dto.LoginDTO;
import com.taxi.system.dto.RegisterDTO;
import com.taxi.system.entity.SysUser;
import com.taxi.system.vo.LoginVO;

public interface SysUserService extends IService<SysUser> {
    LoginVO login(LoginDTO loginDTO);
    void register(RegisterDTO registerDTO);
}