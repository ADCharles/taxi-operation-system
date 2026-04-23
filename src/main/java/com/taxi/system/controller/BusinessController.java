package com.taxi.system.controller;

import com.taxi.system.common.Result;
import com.taxi.system.dto.AuditDTO;
import com.taxi.system.dto.DriverProfileDTO;
import com.taxi.system.entity.Driver;
import com.taxi.system.entity.Orders;
import com.taxi.system.entity.Settlement;
import com.taxi.system.entity.Vehicle;
import com.taxi.system.service.DriverService;
import com.taxi.system.service.OrdersService;
import com.taxi.system.service.SettlementService;
import com.taxi.system.service.VehicleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api")
public class BusinessController {

    @Autowired
    private com.taxi.system.mapper.VehicleMapper vehicleMapper;

    @Autowired
    private com.taxi.system.mapper.OrdersMapper ordersMapper;

    @Autowired
    private DriverService driverService;

    // ========== 司机端接口 ==========

    //  司机提交认证资料
    @PostMapping("/driver/submitProfile")
    public Result<String> submitProfile(@Validated @RequestBody DriverProfileDTO dto) {
        driverService.submitProfile(dto);
        return Result.success("资料提交成功，请等待管理员审核");
    }

    // 新增：司机端取消订单
    @PostMapping("/driver/cancelOrder")
    public Result<String> cancelOrder(Integer orderId, String reason) {
        com.taxi.system.entity.Orders order = ordersService.getById(orderId);
        if (order == null) return Result.error("订单不存在");

        order.setStatus(4); // 4-代表已取消
        order.setRemark("【司机主动取消】原因：" + reason);
        order.setEndTime(java.time.LocalDateTime.now());
        ordersService.updateById(order);

        return Result.success("订单已成功取消！");
    }



    //  查询司机自己的档案状态
    @GetMapping("/driver/myProfile")
    public Result<Driver> getMyProfile(@RequestParam Integer userId) {
        Driver driver = driverService.getDriverByUserId(userId);
        return Result.success(driver);
    }

    // ========== 管理员端接口 ==========

    //  管理员获取待审核司机列表
    @GetMapping("/admin/pendingDrivers")
    public Result<List<Driver>> getPendingDrivers() {
        return Result.success(driverService.getPendingDrivers());
    }

    //  管理员审核司机
    @PostMapping("/admin/auditDriver")
    public Result<String> auditDriver(@Validated @RequestBody AuditDTO dto) {
        driverService.auditDriver(dto);
        return Result.success("审核操作完成");
    }

    @Autowired
    private OrdersService ordersService;


    //  获取所有司机（包含各种状态）以便全面管理
    @GetMapping("/admin/allDrivers")
    public Result<List<java.util.Map<String, Object>>> getAllDrivers() {
        List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        List<com.taxi.system.entity.Driver> drivers = driverService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Driver>()
                        .orderByDesc(com.taxi.system.entity.Driver::getCreateTime)
        );
        for (com.taxi.system.entity.Driver d : drivers) {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("driver", d);
            com.taxi.system.entity.Vehicle v = vehicleMapper.selectOne(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Vehicle>()
                            .eq(com.taxi.system.entity.Vehicle::getDriverId, d.getDriverId())
            );
            map.put("vehicle", v);
            result.add(map);
        }
        return Result.success(result);
    }

    //  修改司机状态（包含离职校验）
    @PostMapping("/admin/changeDriverStatus")
    public Result<String> changeDriverStatus(Integer driverId, Integer status, String reason) {
        com.taxi.system.entity.Driver driver = driverService.getById(driverId);
        if (driver == null) return Result.error("司机不存在");

        if (status == 2) {
            long activeOrders = ordersMapper.selectCount(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders>()
                            .eq(com.taxi.system.entity.Orders::getDriverId, driverId)
                            .in(com.taxi.system.entity.Orders::getStatus, 1, 2)
            );
            if (activeOrders > 0) return Result.error("该司机有未完结的订单，禁止进行离职/开除操作！");
        }

        driver.setStatus(status);
        // 如果是驳回操作，记录原因；如果是通过，清空历史原因
        if (status == 3 && reason != null) {
            driver.setRejectReason(reason);
        } else if (status == 1) {
            driver.setRejectReason("");
        }

        driverService.updateById(driver);
        return Result.success("人事状态操作成功");
    }

    //  获取当前【空闲且在职】的司机列表，用于调度员定向派单
    @GetMapping("/admin/idleDrivers")
    public Result<List<Driver>> getIdleDrivers() {
        // 查找状态为 1(在职) 的司机
        List<Driver> activeDrivers = driverService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Driver>().eq(Driver::getStatus, 1)
        );
        // 过滤掉有未完成订单的司机
        List<Driver> idleDrivers = activeDrivers.stream().filter(d -> {
            long count = ordersMapper.selectCount(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Orders>()
                            .eq(Orders::getDriverId, d.getDriverId())
                            .in(Orders::getStatus, 1, 2)
            );
            return count == 0;
        }).collect(java.util.stream.Collectors.toList());

        return Result.success(idleDrivers);
    }

    //  定向派单 (直接指派给某位司机)
    @PostMapping("/admin/directDispatch")
    public Result<String> directDispatch(@RequestBody Orders order) {
        if (order.getDriverId() == null) return Result.error("必须指定一位司机");

        // 查出该司机绑定的车辆
        Vehicle vehicle = vehicleMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Vehicle>()
                        .eq(Vehicle::getDriverId, order.getDriverId())
        );
        if (vehicle == null) return Result.error("该司机未绑定可用车辆，无法派单");

        order.setVehicleId(vehicle.getVehicleId());
        order.setStatus(1); // 直接跳过待接单，状态变为：1-已接单
        order.setCreateTime(LocalDateTime.now());
        ordersService.save(order);
        return Result.success("定向派单成功！司机端已收到订单。");
    }

    //  管理员对订单进行异常标记 (如绕路扣款说明)
    @PostMapping("/admin/markAbnormal")
    public Result<String> markAbnormal(Integer orderId, String remark, java.math.BigDecimal deduction) {
        Orders order = ordersService.getById(orderId);
        if (order == null) return Result.error("订单不存在");

        order.setRemark("【异常违规】" + remark + " (扣款: " + deduction + "元)");

        // 重新计算车费（不能扣成负数）
        if (deduction != null && order.getFare() != null) {
            java.math.BigDecimal newFare = order.getFare().subtract(deduction);
            if (newFare.compareTo(java.math.BigDecimal.ZERO) < 0) {
                newFare = java.math.BigDecimal.ZERO;
            }
            order.setFare(newFare);
        }

        ordersService.updateById(order);
        return Result.success("异常说明已下发，并成功执行扣款");
    }

    //  获取所有车辆信息
    @GetMapping("/admin/allVehicles")
    public Result<List<Vehicle>> getAllVehicles() {
        return Result.success(vehicleMapper.selectList(null));
    }



    // ========== 订单管理模块 ==========

    //  调度员创建新订单
    @PostMapping("/admin/createOrder")
    public Result<String> createOrder(@RequestBody Orders orders) {
        ordersService.createOrder(orders);
        return Result.success("派发订单成功");
    }

    //  司机查询抢单大厅
    @GetMapping("/driver/pendingOrders")
    public Result<List<Orders>> getPendingOrders() {
        return Result.success(ordersService.getPendingOrders());
    }

    //  司机抢单 (高并发加锁测试)
    @PostMapping("/driver/grabOrder")
    public Result<String> grabOrder(Integer orderId, Integer userId) {
        // 先通过 userId 查出 driverId
        Driver driver = driverService.getDriverByUserId(userId);
        if (driver == null || driver.getStatus() != 1) {
            return Result.error("您尚未完成资质认证，无法接单");
        }

        try {
            ordersService.grabOrder(orderId, driver.getDriverId());
            return Result.success("抢单成功！请尽快前往上车点。");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    @Autowired
    private VehicleService vehicleService;

    // 4 司机查询历史已完成订单
    @GetMapping("/driver/historyOrders")
    public Result<List<com.taxi.system.entity.Orders>> getHistoryOrders(@RequestParam Integer userId) {
        com.taxi.system.entity.Driver driver = driverService.getDriverByUserId(userId);
        if (driver == null) return Result.success(new java.util.ArrayList<>());

        // 核心修复：查询状态为 3(已完成) 和 4(已取消) 的所有历史订单
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders> query =
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        query.eq(com.taxi.system.entity.Orders::getDriverId, driver.getDriverId())
                .in(com.taxi.system.entity.Orders::getStatus, 3, 4)
                .orderByDesc(com.taxi.system.entity.Orders::getCreateTime);

        return Result.success(ordersService.list(query));
    }


    //  管理员：绑定司机与车辆
    @PostMapping("/admin/bindVehicle")
    public Result<String> bindVehicle(Integer vehicleId, Integer driverId) {
        vehicleService.bindDriver(vehicleId, driverId);
        return Result.success("车辆绑定成功");
    }

    //  司机：开始行程
    @PostMapping("/driver/startTrip")
    public Result<String> startTrip(Integer orderId) {
        ordersService.startTrip(orderId);
        return Result.success("行程已开始，请注意安全驾驶");
    }

    //  司机：结束行程 (传入里程和时长)
    @PostMapping("/driver/endTrip")
    public Result<String> endTrip(Integer orderId, Double distance, Integer duration) {
        ordersService.endTrip(orderId, distance, duration);
        return Result.success("行程结束，账单已生成");
    }
    @Autowired
    private SettlementService settlementService;

    // ========== 财务管理模块 ==========

    //  财务人员：一键生成结算单
    @PostMapping("/finance/generateSettlement")
    public Result<String> generateSettlement(@RequestParam String startDate, @RequestParam String endDate) {
        LocalDate start = LocalDate.parse(startDate);
        LocalDate end = LocalDate.parse(endDate);
        if(end.isBefore(start)) return Result.error("结束日期不能早于开始日期");

        try {
            settlementService.generateMonthlySettlement(start, end);
            return Result.success("结算单生成成功！");
        } catch (RuntimeException e) {
            return Result.error(e.getMessage());
        }
    }

    //  财务人员：获取所有结算账单
    @GetMapping("/finance/settlements")
    public Result<List<Settlement>> getSettlements() {
        return Result.success(settlementService.getAllSettlements());
    }


    // 管理员：派发订单至抢单大厅 (不指定司机)
    @PostMapping("/admin/broadcastOrder")
    public Result<String> broadcastOrder(@RequestBody Orders order) {
        order.setStatus(0); // 0-待接单
        order.setDriverId(null); // 置空，等待抢单填入
        order.setVehicleId(null);
        order.setCreateTime(LocalDateTime.now());
        ordersService.save(order);
        return Result.success("订单已成功发往抢单大厅！");
    }

    // 管理员：修改司机资料 (应对老员工信息缺失/错误)
    @PostMapping("/admin/updateDriver")
    public Result<String> updateDriver(@RequestBody Driver driverUpdate) {
        Driver driver = driverService.getById(driverUpdate.getDriverId());
        if (driver == null) return Result.error("司机不存在");
        driver.setName(driverUpdate.getName());
        driver.setPhone(driverUpdate.getPhone());
        driver.setIdCard(driverUpdate.getIdCard());
        driver.setLicenseNo(driverUpdate.getLicenseNo());
        driverService.updateById(driver);
        return Result.success("司机信息修改成功");
    }

    // 管理员：变更车辆状态 (报修/恢复运营)
    @PostMapping("/admin/changeVehicleStatus")
    public Result<String> changeVehicleStatus(Integer vehicleId, Integer status) {
        com.taxi.system.entity.Vehicle vehicle = vehicleMapper.selectById(vehicleId);
        if (vehicle == null) return Result.error("车辆不存在");
        vehicle.setStatus(status);
        vehicleMapper.updateById(vehicle);
        return Result.success(status == 1 ? "车辆已恢复运营" : "车辆已登记为维修状态");
    }

    // 司机：查询自己绑定的车辆信息
    @GetMapping("/driver/myVehicle")
    public Result<com.taxi.system.entity.Vehicle> getMyVehicle(Integer driverId) {
        com.taxi.system.entity.Vehicle vehicle = vehicleMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Vehicle>()
                        .eq(com.taxi.system.entity.Vehicle::getDriverId, driverId)
        );
        return Result.success(vehicle);
    }
    @PostMapping("/driver/applyResign")
    public Result<String> applyResign(Integer driverId) {
        com.taxi.system.entity.Driver driver = driverService.getById(driverId);
        if (driver == null) return Result.error("司机不存在");

        // 校验是否有未完成订单
        long activeOrders = ordersMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders>()
                        .eq(com.taxi.system.entity.Orders::getDriverId, driverId)
                        .in(com.taxi.system.entity.Orders::getStatus, 1, 2)
        );
        if (activeOrders > 0) return Result.error("您有未完成的订单，无法申请离职");

        driver.setStatus(4); // 4代表“申请离职中”
        driverService.updateById(driver);
        return Result.success("离职申请已提交，等待管理员审批");
    }

    // 7.6 司机端：防刷新状态恢复（查询当前是否有执行中的订单）
    @GetMapping("/driver/activeOrder")
    public Result<Orders> getActiveOrder(Integer driverId) {
        Orders order = ordersService.getOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<Orders>()
                        .eq(Orders::getDriverId, driverId)
                        .in(Orders::getStatus, 1, 2) // 1-已接单，2-行驶中
                        .last("LIMIT 1")
        );
        return Result.success(order);
    }

    @PostMapping("/admin/saveVehicle")
    public Result<String> saveVehicle(@RequestBody com.taxi.system.entity.Vehicle vehicle) {
        if (vehicle.getVehicleId() != null) {
            vehicleMapper.updateById(vehicle);
            return Result.success("车辆信息修改成功");
        } else {
            vehicle.setStatus(1); // 默认运营中
            vehicle.setCreateTime(java.time.LocalDateTime.now());
            vehicleMapper.insert(vehicle);
            return Result.success("新车辆录入成功");
        }
    }

    @Autowired
    private com.taxi.system.mapper.PricingRuleMapper pricingRuleMapper;
    @Autowired
    private com.taxi.system.mapper.SettlementDetailMapper settlementDetailMapper;

    // 新增：财务确认单条结算单（打款）
    @PostMapping("/finance/confirmSettlement")
    public Result<String> confirmSettlement(Integer settlementId) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if(s != null) {
            s.setStatus(1); // 1-已确认
            settlementService.updateById(s);
            return Result.success("该结算单已成功确认打款！");
        }
        return Result.error("未找到单据");
    }

    // 新增：查看结算单包含的订单明细
    @GetMapping("/finance/settlementDetails")
    public Result<List<com.taxi.system.entity.SettlementDetail>> getSettlementDetails(Integer settlementId) {
        return Result.success(settlementDetailMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>()
                        .eq(com.taxi.system.entity.SettlementDetail::getSettlementId, settlementId)
        ));
    }

    // 新增：获取计费规则历史
    @GetMapping("/finance/pricingRules")
    public Result<List<com.taxi.system.entity.PricingRule>> getPricingRules() {
        return Result.success(pricingRuleMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.PricingRule>()
                        .orderByDesc(com.taxi.system.entity.PricingRule::getCreateTime)
        ));
    }

    // 新增：发布新计费规则 (自动停用旧规则)
    @PostMapping("/finance/addPricingRule")
    @org.springframework.transaction.annotation.Transactional
    public Result<String> addPricingRule(@RequestBody com.taxi.system.entity.PricingRule rule) {
        // 将所有旧规则置为停用(0)
        com.taxi.system.entity.PricingRule oldRule = new com.taxi.system.entity.PricingRule();
        oldRule.setStatus(0);
        pricingRuleMapper.update(oldRule, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<com.taxi.system.entity.PricingRule>());

        // 插入新规则
        rule.setStatus(1);
        rule.setCreateTime(java.time.LocalDateTime.now());
        rule.setEffectiveDate(java.time.LocalDate.now());
        pricingRuleMapper.insert(rule);
        return Result.success("新计费规则已生效，之后的订单将按新规则核算。");
    }

    @GetMapping("/admin/allOrders")
    public Result<List<com.taxi.system.entity.Orders>> getAllOrders() {
        return Result.success(ordersMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders>()
                        .orderByDesc(com.taxi.system.entity.Orders::getCreateTime)
        ));
    }

    @PostMapping("/finance/updatePricingRule")
    public Result<String> updatePricingRule(@RequestBody com.taxi.system.entity.PricingRule rule) {
        if (rule.getRuleId() == null) return Result.error("缺少方案ID，无法修改");
        pricingRuleMapper.updateById(rule);
        return Result.success("当前计费方案已成功修改！");
    }

}