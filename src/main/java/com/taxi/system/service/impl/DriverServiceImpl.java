package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.dto.AuditDTO;
import com.taxi.system.dto.DriverProfileDTO;
import com.taxi.system.entity.Driver;
import com.taxi.system.mapper.DriverMapper;
import com.taxi.system.service.DriverService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DriverServiceImpl extends ServiceImpl<DriverMapper, Driver> implements DriverService {

    @Override
    public void submitProfile(DriverProfileDTO dto) {
        LambdaQueryWrapper<Driver> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Driver::getUserId, dto.getUserId());
        Driver existingDriver = this.getOne(queryWrapper);

        if (existingDriver != null) {
            // 如果已经被驳回（状态3），则允许更新信息并重新提交审核
            if (existingDriver.getStatus() == 3) {
                existingDriver.setName(dto.getName());
                existingDriver.setLicenseNo(dto.getLicenseNo());
                existingDriver.setPhone(dto.getPhone());
                existingDriver.setIdCard(dto.getIdCard());
                existingDriver.setIdCardPhoto(dto.getIdCardPhoto());
                existingDriver.setLicensePhoto(dto.getLicensePhoto());
                existingDriver.setStatus(0); // 重置为待审核
                this.updateById(existingDriver);
                return;
            } else {
                throw new RuntimeException("您已提交过资质认证，当前状态不允许重复提交");
            }
        }

        // 首次提交
        Driver driver = new Driver();
        driver.setUserId(dto.getUserId());
        driver.setName(dto.getName());
        driver.setLicenseNo(dto.getLicenseNo());
        driver.setPhone(dto.getPhone());
        driver.setIdCard(dto.getIdCard());
        driver.setIdCardPhoto(dto.getIdCardPhoto());
        driver.setLicensePhoto(dto.getLicensePhoto());
        driver.setStatus(0);
        driver.setCreateTime(LocalDateTime.now());

        this.save(driver);
    }

    @Override
    public List<Driver> getPendingDrivers() {
        // 查询所有状态为 0（待审核）的司机
        LambdaQueryWrapper<Driver> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Driver::getStatus, 0);
        return this.list(queryWrapper);
    }

    @Override
    public void auditDriver(AuditDTO dto) {
        Driver driver = this.getById(dto.getDriverId());
        if (driver == null) {
            throw new RuntimeException("未找到该司机记录");
        }

        driver.setStatus(dto.getStatus());
        // 如果审核通过（状态为1-在职），自动设置入职日期为今天
        if (dto.getStatus() == 1) {
            driver.setHireDate(LocalDate.now());
        }

        this.updateById(driver);
    }

    @Override
    public Driver getDriverByUserId(Integer userId) {
        LambdaQueryWrapper<Driver> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Driver::getUserId, userId);
        return this.getOne(queryWrapper);
    }
}