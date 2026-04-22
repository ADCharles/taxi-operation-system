package com.taxi.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.taxi.system.entity.Orders;
import com.taxi.system.entity.PricingRule;
import com.taxi.system.entity.Settlement;
import com.taxi.system.entity.SettlementDetail;
import com.taxi.system.mapper.OrdersMapper;
import com.taxi.system.mapper.PricingRuleMapper;
import com.taxi.system.mapper.SettlementDetailMapper;
import com.taxi.system.mapper.SettlementMapper;
import com.taxi.system.service.SettlementService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SettlementServiceImpl extends ServiceImpl<SettlementMapper, Settlement> implements SettlementService {

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private SettlementDetailMapper settlementDetailMapper;

    @Autowired
    private PricingRuleMapper pricingRuleMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void generateMonthlySettlement(LocalDate periodStart, LocalDate periodEnd) {
        // 为了包含最后一天的全天数据，将结束时间设为那天的 23:59:59
        LocalDateTime endDateTime = periodEnd.atTime(LocalTime.MAX);
        LocalDateTime startDateTime = periodStart.atStartOfDay();

        // 1. 查询该周期内所有【已完成(status=3)】的订单
        LambdaQueryWrapper<Orders> orderQuery = new LambdaQueryWrapper<>();
        orderQuery.eq(Orders::getStatus, 3)
                .ge(Orders::getEndTime, startDateTime)
                .le(Orders::getEndTime, endDateTime);
        List<Orders> completedOrders = ordersMapper.selectList(orderQuery);

        if (completedOrders == null || completedOrders.isEmpty()) {
            throw new RuntimeException("该周期内没有已完成的订单，无法生成结算单");
        }

        // 2. 获取当前有效的计费规则，获取司机分成比例 (例如 0.8)
        PricingRule rule = pricingRuleMapper.selectOne(
                new LambdaQueryWrapper<PricingRule>().eq(PricingRule::getStatus, 1).last("LIMIT 1")
        );
        if (rule == null) throw new RuntimeException("系统未配置有效的计费规则，无法计算分成");
        BigDecimal driverRate = rule.getDriverRate();

        // 3. 核心计算：按司机 driverId 将订单分组
        Map<Integer, List<Orders>> ordersByDriver = completedOrders.stream()
                .collect(Collectors.groupingBy(Orders::getDriverId));

        // 4. 遍历每个司机，生成结算主记录和明细
        for (Map.Entry<Integer, List<Orders>> entry : ordersByDriver.entrySet()) {
            Integer driverId = entry.getKey();
            List<Orders> driverOrders = entry.getValue();

            // 防重处理：如果该司机在这个周期内已经生成过结算单，则跳过（避免重复结算）
            LambdaQueryWrapper<Settlement> checkQuery = new LambdaQueryWrapper<>();
            checkQuery.eq(Settlement::getDriverId, driverId)
                    .eq(Settlement::getPeriodStart, periodStart)
                    .eq(Settlement::getPeriodEnd, periodEnd);
            if (this.count(checkQuery) > 0) continue;

            // 计算汇总数据
            int orderCount = driverOrders.size();
            BigDecimal totalFare = driverOrders.stream()
                    .map(Orders::getFare)
                    .reduce(BigDecimal.ZERO, BigDecimal::add); // 累加该司机所有订单的总金额

            BigDecimal driverShare = totalFare.multiply(driverRate).setScale(2, java.math.RoundingMode.HALF_UP);
            BigDecimal platformShare = totalFare.subtract(driverShare);

            // 保存结算单主表
            Settlement settlement = new Settlement();
            settlement.setDriverId(driverId);
            settlement.setPeriodStart(periodStart);
            settlement.setPeriodEnd(periodEnd);
            settlement.setOrderCount(orderCount);
            settlement.setTotalFare(totalFare);
            settlement.setDriverShare(driverShare);
            settlement.setPlatformShare(platformShare);
            settlement.setStatus(0); // 0-待确认
            settlement.setCreateTime(LocalDateTime.now());
            this.save(settlement);

            // 保存结算明细表
            for (Orders order : driverOrders) {
                SettlementDetail detail = new SettlementDetail();
                detail.setSettlementId(settlement.getSettlementId()); // 拿到刚刚插入返回的主键ID
                detail.setOrderId(order.getOrderId());
                detail.setOrderTime(order.getEndTime());
                detail.setOrderFare(order.getFare());
                settlementDetailMapper.insert(detail);
            }
        }
    }

    @Override
    public List<Settlement> getAllSettlements() {
        // 按创建时间倒序返回所有结算单
        LambdaQueryWrapper<Settlement> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.orderByDesc(Settlement::getCreateTime);
        return this.list(queryWrapper);
    }
}