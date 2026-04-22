package com.taxi.system.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.taxi.system.entity.Settlement;
import java.time.LocalDate;
import java.util.List;

public interface SettlementService extends IService<Settlement> {
    // 财务人员：一键生成指定月份的结算单
    void generateMonthlySettlement(LocalDate periodStart, LocalDate periodEnd);

    // 查询所有已生成的结算单
    List<Settlement> getAllSettlements();
}