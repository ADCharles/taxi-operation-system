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
        LocalDateTime startDateTime = periodStart.atStartOfDay();
        LocalDateTime endDateTime = periodEnd.atTime(LocalTime.MAX);

        // 【核心修复1：防重复计算】
        // 只查询该时间段内、已完成(status=3)、且【没有被写入过 settlement_detail 表】的订单！
        List<Orders> completedOrders = ordersMapper.selectList(
                new LambdaQueryWrapper<Orders>()
                        .eq(Orders::getStatus, 3)
                        .ge(Orders::getEndTime, startDateTime)
                        .le(Orders::getEndTime, endDateTime)
                        .notInSql(Orders::getOrderId, "SELECT order_id FROM settlement_detail") // 绝对杜绝同一个订单被二次结算
        );

        if (completedOrders == null || completedOrders.isEmpty()) {
            throw new RuntimeException("该周期内没有未结算的订单（或订单已全部结算完毕），无需重复生成！");
        }

        // 获取历史所有的计费规则，按生效时间倒序排好，备用
        List<PricingRule> allRules = pricingRuleMapper.selectList(
                new LambdaQueryWrapper<PricingRule>().orderByDesc(PricingRule::getEffectiveDate)
        );

        Map<Integer, List<Orders>> ordersByDriver = completedOrders.stream().collect(Collectors.groupingBy(Orders::getDriverId));

        for (Map.Entry<Integer, List<Orders>> entry : ordersByDriver.entrySet()) {
            Integer driverId = entry.getKey();
            // 【核心修复2：屏蔽虚拟占位司机】
            if (driverId == null || driverId == 0) continue;

            List<Orders> driverOrders = entry.getValue();
            BigDecimal totalFare = BigDecimal.ZERO;
            BigDecimal driverShareTotal = BigDecimal.ZERO;

            for (Orders order : driverOrders) {
                totalFare = totalFare.add(order.getFare());

                // 【核心修复3：历史规则回溯】
                // 找到订单结束那天，系统中处于生效状态的最新那条规则
                BigDecimal currentDriverRate = new BigDecimal("0.80"); // 默认兜底分成 80%
                for (PricingRule r : allRules) {
                    if (!r.getEffectiveDate().isAfter(order.getEndTime().toLocalDate())) {
                        currentDriverRate = r.getDriverRate();
                        break;
                    }
                }

                // 按照订单发生【当时】的分成比例计算这笔订单的利润
                BigDecimal singleShare = order.getFare().multiply(currentDriverRate).setScale(2, java.math.RoundingMode.HALF_UP);
                driverShareTotal = driverShareTotal.add(singleShare);
            }

            BigDecimal platformShareTotal = totalFare.subtract(driverShareTotal);

            // 1. 保存结算单主表
            Settlement settlement = new Settlement();
            settlement.setDriverId(driverId);
            settlement.setPeriodStart(periodStart);
            settlement.setPeriodEnd(periodEnd);
            settlement.setOrderCount(driverOrders.size());
            settlement.setTotalFare(totalFare);
            settlement.setDriverShare(driverShareTotal);
            settlement.setPlatformShare(platformShareTotal);
            settlement.setStatus(0);
            settlement.setCreateTime(LocalDateTime.now());
            this.save(settlement);

            // 2. 保存结算明细表
            for (Orders order : driverOrders) {
                SettlementDetail detail = new SettlementDetail();
                detail.setSettlementId(settlement.getSettlementId());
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