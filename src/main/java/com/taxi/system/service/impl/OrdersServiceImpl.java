package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.entity.Orders;
import com.taxi.system.mapper.OrdersMapper;
import com.taxi.system.service.OrdersService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class OrdersServiceImpl extends ServiceImpl<OrdersMapper, Orders> implements OrdersService {

    @Override
    public void createOrder(Orders orders) {
        orders.setStatus(0); // 0-待接单
        orders.setCreateTime(LocalDateTime.now());
        // 调度员派单时，默认分配一个虚拟车辆ID（实际业务中应该是司机接单后绑定自己的车辆，为了满足外键不为空，先填0或前端传）
        orders.setDriverId(0);
        orders.setVehicleId(0);
        this.save(orders);
    }

    @Override
    public List<Orders> getPendingOrders() {
        LambdaQueryWrapper<Orders> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Orders::getStatus, 0); // 查询待接单状态的订单
        return this.list(queryWrapper);
    }

    @Autowired
    private com.taxi.system.mapper.PricingRuleMapper pricingRuleMapper;

    @Override
    public void startTrip(Integer orderId) {
        Orders order = this.getById(orderId);
        if (order.getStatus() != 1) throw new RuntimeException("订单状态异常");
        order.setStatus(2); // 2-行驶中
        order.setStartTime(LocalDateTime.now());
        this.updateById(order);
    }

    @Override
    @Transactional
    public void endTrip(Integer orderId, Double distance, Integer duration) {
        Orders order = this.getById(orderId);
        if (order.getStatus() != 2) throw new RuntimeException("行程未开始或已结束");

        // 1. 获取当前启用的计费规则
        com.taxi.system.entity.PricingRule rule = pricingRuleMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.PricingRule>()
                        .eq(com.taxi.system.entity.PricingRule::getStatus, 1)
                        .last("LIMIT 1")
        );
        if (rule == null) throw new RuntimeException("系统未配置计费规则");

        // 2. 计算费用 (起步价 + 超出里程费 + 时长费)
        java.math.BigDecimal totalFare = rule.getBaseFare();
        double extraDistance = distance - rule.getBaseDistance().doubleValue();
        if (extraDistance > 0) {
            totalFare = totalFare.add(rule.getPricePerKm().multiply(java.math.BigDecimal.valueOf(extraDistance)));
        }
        totalFare = totalFare.add(rule.getPricePerMin().multiply(java.math.BigDecimal.valueOf(duration)));

        // 3. 更新订单信息
        order.setEndTime(LocalDateTime.now());
        order.setDistance(java.math.BigDecimal.valueOf(distance));
        order.setDuration(duration);
        order.setFare(totalFare);
        order.setStatus(3); // 3-已完成
        this.updateById(order);
    }


    // ！！！！！并发控制——————加入 @Transactional 开启事务，配合 FOR UPDATE 形成的并发控制
    @Autowired
    private com.taxi.system.mapper.VehicleMapper vehicleMapper; // 确保顶部注入了 VehicleMapper

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void grabOrder(Integer orderId, Integer driverId) {
        Orders order = this.baseMapper.selectForUpdate(orderId);
        if (order == null) throw new RuntimeException("订单不存在");
        if (order.getStatus() != 0) throw new RuntimeException("手慢了，该订单已被其他司机抢走！");

        // 查询该司机的真实车辆
        com.taxi.system.entity.Vehicle vehicle = vehicleMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Vehicle>()
                        .eq(com.taxi.system.entity.Vehicle::getDriverId, driverId)
        );
        if (vehicle == null) throw new RuntimeException("您当前未绑定有效的运营车辆，无法接单");

        order.setStatus(1);
        order.setDriverId(driverId);
        order.setVehicleId(vehicle.getVehicleId()); // 抢单时真正绑定车辆
        this.updateById(order);
    }
}