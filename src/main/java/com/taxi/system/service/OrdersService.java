package com.taxi.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taxi.system.entity.Orders;
import java.util.List;

public interface OrdersService extends IService<Orders> {
    void createOrder(Orders orders); // 调度员派发订单
    List<Orders> getPendingOrders(); // 司机获取待接单列表
    void grabOrder(Integer orderId, Integer driverId); // 司机抢单（带锁机制）
    void startTrip(Integer orderId); // 开始行程
    void endTrip(Integer orderId, Double distance, Integer duration); // 结束行程并计费
}