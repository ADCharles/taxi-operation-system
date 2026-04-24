package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.dto.AuditDTO;
import com.taxi.system.dto.DriverProfileDTO;
import com.taxi.system.entity.Driver;
import com.taxi.system.entity.Vehicle;
import com.taxi.system.mapper.DriverMapper;
import com.taxi.system.mapper.VehicleMapper;
import com.taxi.system.service.DriverService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class DriverServiceImpl extends ServiceImpl<DriverMapper, Driver> implements DriverService {

    @Autowired
    private VehicleMapper vehicleMapper; // 注入车辆Mapper

    @Override
    @Transactional(rollbackFor = Exception.class) // 开启事务保证一致性
    public void submitProfile(DriverProfileDTO dto) {
        LambdaQueryWrapper<Driver> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Driver::getUserId, dto.getUserId());
        Driver existingDriver = this.getOne(queryWrapper);

        Driver driverToSave;

        if (existingDriver != null) {
            if (existingDriver.getStatus() == 3 || existingDriver.getStatus() == 2) {
                existingDriver.setName(dto.getName());
                existingDriver.setLicenseNo(dto.getLicenseNo());
                existingDriver.setPhone(dto.getPhone());
                existingDriver.setIdCard(dto.getIdCard());
                existingDriver.setIdCardPhoto(dto.getIdCardPhoto());
                existingDriver.setLicensePhoto(dto.getLicensePhoto());
                existingDriver.setStatus(0); // 重置为待审核
                existingDriver.setRejectReason(""); // 清空历史驳回理由
                this.updateById(existingDriver);
                driverToSave = existingDriver;
            } else {
                throw new RuntimeException("您当前的在职状态不允许重复提交应聘申请");
            }
        } else {
            // 首次提交
            driverToSave = new Driver();
            driverToSave.setUserId(dto.getUserId());
            driverToSave.setName(dto.getName());
            driverToSave.setLicenseNo(dto.getLicenseNo());
            driverToSave.setPhone(dto.getPhone());
            driverToSave.setIdCard(dto.getIdCard());
            driverToSave.setIdCardPhoto(dto.getIdCardPhoto());
            driverToSave.setLicensePhoto(dto.getLicensePhoto());
            driverToSave.setStatus(0);
            driverToSave.setCreateTime(LocalDateTime.now());
            this.save(driverToSave); // MyBatis-Plus 会自动将生成的主键填入 driverToSave.driverId
        }

        // 处理绑定的车辆信息
        LambdaQueryWrapper<Vehicle> vQuery = new LambdaQueryWrapper<>();
        vQuery.eq(Vehicle::getDriverId, driverToSave.getDriverId());
        Vehicle vehicle = vehicleMapper.selectOne(vQuery);

        if (vehicle == null) {
            vehicle = new Vehicle();
            vehicle.setDriverId(driverToSave.getDriverId());
            vehicle.setPlateNo(dto.getPlateNo());
            vehicle.setModel(dto.getModel());
            vehicle.setColor(dto.getColor());
            vehicle.setSeatCount(4);
            vehicle.setStatus(1); // 默认车辆状态良好
            vehicle.setCreateTime(LocalDateTime.now());
            vehicleMapper.insert(vehicle);
        } else {
            // 如果车辆存在，则更新
            vehicle.setPlateNo(dto.getPlateNo());
            vehicle.setModel(dto.getModel());
            vehicle.setColor(dto.getColor());
            vehicleMapper.updateById(vehicle);
        }
    }

    // ... 下方 getPendingDrivers, auditDriver, getDriverByUserId 保持不变 ...
    @Override
    public List<Driver> getPendingDrivers() {
        return this.list(new LambdaQueryWrapper<Driver>().eq(Driver::getStatus, 0));
    }

    @Override
    public void auditDriver(AuditDTO dto) {
        Driver driver = this.getById(dto.getDriverId());
        if (driver == null) throw new RuntimeException("未找到该司机记录");
        driver.setStatus(dto.getStatus());
        if (dto.getStatus() == 1) driver.setHireDate(LocalDate.now());
        this.updateById(driver);
    }

    @Override
    public Driver getDriverByUserId(Integer userId) {
        return this.getOne(new LambdaQueryWrapper<Driver>().eq(Driver::getUserId, userId));
    }
}