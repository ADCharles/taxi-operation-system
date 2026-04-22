package com.taxi.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taxi.system.dto.AuditDTO;
import com.taxi.system.dto.DriverProfileDTO;
import com.taxi.system.entity.Driver;
import java.util.List;

public interface DriverService extends IService<Driver> {
    void submitProfile(DriverProfileDTO dto);
    List<Driver> getPendingDrivers();
    void auditDriver(AuditDTO dto);
    Driver getDriverByUserId(Integer userId);
}