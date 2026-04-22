package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.common.PasswordUtils;
import com.taxi.system.dto.LoginDTO;
import com.taxi.system.dto.RegisterDTO;
import com.taxi.system.entity.Role;
import com.taxi.system.entity.SysUser;
import com.taxi.system.mapper.RoleMapper;
import com.taxi.system.mapper.SysUserMapper;
import com.taxi.system.service.SysUserService;
import com.taxi.system.vo.LoginVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements SysUserService {

    @Autowired
    private RoleMapper roleMapper;

    @Override
    public LoginVO login(LoginDTO loginDTO) {
        // 1. 将前端的 type 映射为数据库中的 role_code
        String roleCode = getRoleCodeByType(loginDTO.getType());

        // 2. 根据用户名查询用户
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, loginDTO.getUsername());
        SysUser user = this.getOne(queryWrapper);

        if (user == null) {
            throw new RuntimeException("用户不存在");
        }

        // 3. 校验加密后的密码
        String hashPassword = PasswordUtils.hashPassword(loginDTO.getPassword());
        if (!user.getPasswordHash().equals(hashPassword)) {
            throw new RuntimeException("密码错误");
        }

        // 4. 校验该用户是否属于当前登录的角色页面
        Role role = roleMapper.selectById(user.getRoleId());
        if (role == null || !role.getRoleCode().equals(roleCode)) {
            throw new RuntimeException("用户类型不匹配，请前往对应的入口登录");
        }

        // 5. 校验用户状态是否启用
        if (user.getStatus() == 0) {
            throw new RuntimeException("账号已被禁用");
        }

        // 6. 登录成功，更新最后登录时间
        user.setLastLogin(LocalDateTime.now());
        this.updateById(user);

        // 7. 封装并返回安全的用户信息（不包含密码）
        LoginVO loginVO = new LoginVO();
        loginVO.setUserId(user.getUserId());
        loginVO.setUsername(user.getUsername());
        loginVO.setRealName(user.getRealName());
        loginVO.setRoleCode(role.getRoleCode());
        loginVO.setType(loginDTO.getType());

        return loginVO;
    }

    @Override
    public void register(RegisterDTO registerDTO) {
        // 1. 校验两次密码是否一致
        if (!registerDTO.getPassword().equals(registerDTO.getPasswordConfirm())) {
            throw new RuntimeException("两次输入的密码不一致");
        }

        // 2. 检查用户名是否已被注册
        LambdaQueryWrapper<SysUser> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysUser::getUsername, registerDTO.getUsername());
        long count = this.count(queryWrapper);
        if (count > 0) {
            throw new RuntimeException("用户名已存在");
        }

        // 3. 获取并校验对应的系统角色
        String roleCode = getRoleCodeByType(registerDTO.getType());
        LambdaQueryWrapper<Role> roleQuery = new LambdaQueryWrapper<>();
        roleQuery.eq(Role::getRoleCode, roleCode);
        Role role = roleMapper.selectOne(roleQuery);
        if (role == null) {
            throw new RuntimeException("系统角色未初始化，请检查数据库中的 role 表");
        }

        // 4. 插入系统用户表
        SysUser newUser = new SysUser();
        newUser.setUsername(registerDTO.getUsername());
        newUser.setPasswordHash(PasswordUtils.hashPassword(registerDTO.getPassword())); // 密码哈希入库
        newUser.setRealName(registerDTO.getUsername()); // 注册页未要求填写真实姓名，暂用用户名代替
        newUser.setRoleId(role.getRoleId());
        newUser.setStatus(1); // 默认启用状态
        newUser.setCreateTime(LocalDateTime.now());

        this.save(newUser);
    }

    /**
     * 辅助方法：将前端传入的 type 映射为数据库中的 role_code
     */
    private String getRoleCodeByType(String type) {
        switch (type) {
            case "driver":
                return "DRIVER";
            case "manager":
                return "ADMIN";
            case "finance":
                return "FINANCE";
            default:
                throw new RuntimeException("未知的用户类型");
        }
    }
}