package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.entity.Vehicle;
import com.taxi.system.mapper.VehicleMapper;
import com.taxi.system.service.VehicleService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class VehicleServiceImpl extends ServiceImpl<VehicleMapper, Vehicle> implements VehicleService {
    @Override
    public void bindDriver(Integer vehicleId, Integer driverId) {
        Vehicle vehicle = this.getById(vehicleId);
        if (vehicle == null) throw new RuntimeException("车辆不存在");
        vehicle.setDriverId(driverId);
        this.updateById(vehicle);
    }

    @Override
    public List<Vehicle> getOperatingVehicles() {
        return this.list(new LambdaQueryWrapper<Vehicle>().eq(Vehicle::getStatus, 1));
    }
}