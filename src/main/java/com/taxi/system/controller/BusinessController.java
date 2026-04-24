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

    // 1. 司机端：查询自己的所有结算单
    @GetMapping("/driver/mySettlements")
    public Result<List<com.taxi.system.entity.Settlement>> getMySettlements(Integer driverId) {
        return Result.success(settlementService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Settlement>()
                        .eq(com.taxi.system.entity.Settlement::getDriverId, driverId)
                        .orderByDesc(com.taxi.system.entity.Settlement::getCreateTime)
        ));
    }

    // 2. 司机端：确认结算单无误
    @PostMapping("/driver/confirmSettlement")
    public Result<String> driverConfirmSettlement(Integer settlementId) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if(s != null && (s.getStatus() == 0 || s.getStatus() == 5)) {
            s.setStatus(1); // 1-司机已确认
            settlementService.updateById(s);
            return Result.success("账单确认成功，已提交财务等待打款");
        }
        return Result.error("单据状态异常");
    }

    // 3. 司机端：对结算单提出异议
    @PostMapping("/driver/disputeSettlement")
    public Result<String> driverDisputeSettlement(Integer settlementId, String reason) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if(s != null && s.getStatus() == 0) {
            s.setStatus(3); // 3-异议中
            settlementService.updateById(s);

            com.taxi.system.entity.Driver driver = driverService.getById(s.getDriverId());
            if(driver != null) {
                driver.setRejectReason(reason); // 复用字段写入最新诉求
                driverService.updateById(driver);
            }
            return Result.success("异议已提交给财务，请等待核查");
        }
        return Result.error("单据状态异常");
    }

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

            long unsettledCount = settlementService.count(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Settlement>()
                            .eq(com.taxi.system.entity.Settlement::getDriverId, driverId)
                            .in(com.taxi.system.entity.Settlement::getStatus, 0, 3)
            );
            if (unsettledCount > 0) return Result.error("该司机存在未结清或有异议的财务账单，禁止强制开除/批准离职！");
        }

        driver.setStatus(status);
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
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public Result<String> markAbnormal(Integer orderId, String remark, java.math.BigDecimal deduction) {
        com.taxi.system.entity.Orders order = ordersService.getById(orderId);
        if (order == null) return Result.error("订单不存在");

        String extraMsg = "";
        // 风控检查：该订单是否已被圈入结算单？
        com.taxi.system.entity.SettlementDetail detail = settlementDetailMapper.selectOne(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>()
                        .eq(com.taxi.system.entity.SettlementDetail::getOrderId, orderId).last("LIMIT 1")
        );

        if (detail != null) {
            com.taxi.system.entity.Settlement s = settlementService.getById(detail.getSettlementId());
            if (s.getStatus() == 1 || s.getStatus() == 2) {
                return Result.error("绝密风控拦截：该订单的财务账单已出款或结清，绝对禁止修改！");
            }
            // 如果账单还在【待确认/异议中】，允许修改，但原账单数据已失效，必须销毁！
            settlementDetailMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>().eq(com.taxi.system.entity.SettlementDetail::getSettlementId, s.getSettlementId()));
            settlementService.removeById(s.getSettlementId());
            extraMsg = "（触发联动：原争议结算单已被系统强制销毁，请通知财务重新生成最新账单）";
        }

        // 修改金额逻辑 (deduction 为正数是扣款，负数是加钱补偿)
        String actionType = deduction.compareTo(java.math.BigDecimal.ZERO) < 0 ? "补偿加钱" : "违规扣款";
        order.setRemark("【调度修正】" + remark + " (" + actionType + ": " + deduction.abs() + "元)");

        if (order.getFare() != null) {
            java.math.BigDecimal newFare = order.getFare().subtract(deduction);
            if (newFare.compareTo(java.math.BigDecimal.ZERO) < 0) newFare = java.math.BigDecimal.ZERO;
            order.setFare(newFare);
        }
        ordersService.updateById(order);
        return Result.success("订单金额修正成功！" + extraMsg);
    }
    // 司机主动撤销离职申请
    @PostMapping("/driver/revokeResign")
    public Result<String> revokeResign(Integer driverId) {
        com.taxi.system.entity.Driver driver = driverService.getById(driverId);
        if (driver != null && driver.getStatus() == 4) {
            driver.setStatus(1); // 恢复为正常在岗
            driverService.updateById(driver);
            return Result.success("已成功撤销离职申请，恢复在岗状态");
        }
        return Result.error("当前状态无法撤销离职");
    }

    // 财务宏观月度对账数据统计
    @GetMapping("/finance/monthlyStats")
    public Result<java.util.Map<String, Object>> getMonthlyStats(String startDate, String endDate) {
        java.time.LocalDate start = java.time.LocalDate.parse(startDate);
        java.time.LocalDate end = java.time.LocalDate.parse(endDate);

        List<com.taxi.system.entity.Settlement> list = settlementService.list(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Settlement>()
                        .ge(com.taxi.system.entity.Settlement::getPeriodStart, start)
                        .le(com.taxi.system.entity.Settlement::getPeriodEnd, end)
        );

        int totalOrders = list.stream().mapToInt(com.taxi.system.entity.Settlement::getOrderCount).sum();
        java.math.BigDecimal totalFare = list.stream().map(com.taxi.system.entity.Settlement::getTotalFare).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal driverShare = list.stream().map(com.taxi.system.entity.Settlement::getDriverShare).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        java.math.BigDecimal platformShare = list.stream().map(com.taxi.system.entity.Settlement::getPlatformShare).reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add);

        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("totalOrders", totalOrders);
        map.put("totalFare", totalFare);
        map.put("driverShare", driverShare);
        map.put("platformShare", platformShare);

        return Result.success(map);
    }

    //  获取所有车辆信息
    @GetMapping("/admin/allVehicles")
    public Result<List<Vehicle>> getAllVehicles() {
        return Result.success(vehicleMapper.selectList(null));
    }



    // ========== 订单管理模块 ==========



    @GetMapping("/finance/getDisputeReason")
    public Result<java.util.Map<String, String>> getDisputeReason(Integer driverId) {
        java.util.Map<String, String> resultMap = new java.util.HashMap<>();

        if (driverId == null) {
            resultMap.put("reason", "未接收到司机ID参数");
            return Result.success(resultMap);
        }

        com.taxi.system.entity.Driver driver = driverService.getById(driverId);
        if (driver != null && driver.getRejectReason() != null && !driver.getRejectReason().trim().isEmpty()) {
            resultMap.put("reason", driver.getRejectReason());
        } else {
            resultMap.put("reason", "司机未填写详细说明或数据库读取为空");
        }

        return Result.success(resultMap);
    }

    @PostMapping("/finance/rejectDispute")
    public Result<String> rejectDispute(Integer settlementId) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if (s != null && s.getStatus() == 3) {
            s.setStatus(5); // 5-申诉驳回
            settlementService.updateById(s);
            return Result.success("已拒绝反驳！账单已锁定，将强制要求司机确认。");
        }
        return Result.error("账单状态异常");
    }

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

    @PostMapping("/finance/agreeDispute")
    @org.springframework.transaction.annotation.Transactional(rollbackFor = Exception.class)
    public Result<String> agreeDispute(Integer settlementId) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if (s != null && s.getStatus() == 3) {
            com.taxi.system.entity.Driver driver = driverService.getById(s.getDriverId());
            String reason = (driver != null && driver.getRejectReason() != null) ? driver.getRejectReason() : "无明确说明";

            List<com.taxi.system.entity.SettlementDetail> details = settlementDetailMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>()
                            .eq(com.taxi.system.entity.SettlementDetail::getSettlementId, settlementId)
            );
            for(com.taxi.system.entity.SettlementDetail detail : details) {
                com.taxi.system.entity.Orders order = ordersService.getById(detail.getOrderId());
                if (order != null) {
                    // 【核心修复】：直接覆盖！不要再拼接 oldRemark，保证调度端只看到最干净的当前申诉！
                    order.setRemark("【财务打回】司机申诉：" + reason);
                    ordersService.updateById(order);
                }
            }

            // 销毁结算单，释放订单
            settlementDetailMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>().eq(com.taxi.system.entity.SettlementDetail::getSettlementId, settlementId));
            settlementService.removeById(settlementId);

            // 清理掉司机的申诉理由，避免下次干扰
            if (driver != null) {
                driver.setRejectReason("");
                driverService.updateById(driver);
            }

            return Result.success("已同意反驳！原争议账单已销毁，订单已打回给调度端重新审核。");
        }
        return Result.error("账单状态异常");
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

        // 风控1：校验是否有未完成订单
        long activeOrders = ordersMapper.selectCount(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders>()
                        .eq(com.taxi.system.entity.Orders::getDriverId, driverId)
                        .in(com.taxi.system.entity.Orders::getStatus, 1, 2)
        );
        if (activeOrders > 0) return Result.error("您有未完成的订单，无法申请离职");

        // 风控2：校验是否有未结清的财务账单 (0-待确认/待打款, 3-异议中)
        long unsettledCount = settlementService.count(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Settlement>()
                        .eq(com.taxi.system.entity.Settlement::getDriverId, driverId)
                        .in(com.taxi.system.entity.Settlement::getStatus, 0, 3)
        );
        if (unsettledCount > 0) return Result.error("您存在未结清或有异议的财务账单，请等待财务处理完毕后再申请离职");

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
    @PostMapping("/finance/paySettlement")
    public Result<String> paySettlement(Integer settlementId) {
        com.taxi.system.entity.Settlement s = settlementService.getById(settlementId);
        if(s != null && s.getStatus() == 1) {
            s.setStatus(2); // 2-资金结清
            settlementService.updateById(s);
            return Result.success("系统状态已更新为：已结清");
        }
        return Result.error("打款失败");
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
    public Result<List<java.util.Map<String, Object>>> getAllOrders() {
        List<com.taxi.system.entity.Orders> orders = ordersMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.Orders>()
                        .orderByDesc(com.taxi.system.entity.Orders::getCreateTime)
        );

        List<java.util.Map<String, Object>> result = new java.util.ArrayList<>();
        for(com.taxi.system.entity.Orders o : orders) {
            java.util.Map<String, Object> map = new java.util.HashMap<>();
            map.put("order", o);

            // 查询该订单是否在结算明细表中
            long count = settlementDetailMapper.selectCount(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.taxi.system.entity.SettlementDetail>()
                            .eq(com.taxi.system.entity.SettlementDetail::getOrderId, o.getOrderId())
            );
            map.put("isSettled", count > 0);
            result.add(map);
        }
        return Result.success(result);
    }

    @PostMapping("/finance/updatePricingRule")
    public Result<String> updatePricingRule(@RequestBody com.taxi.system.entity.PricingRule rule) {
        if (rule.getRuleId() == null) return Result.error("缺少方案ID，无法修改");
        pricingRuleMapper.updateById(rule);
        return Result.success("当前计费方案已成功修改！");
    }

}