package com.taxi.system.controller;

import com.taxi.system.common.Result;
import com.taxi.system.dto.AuditDTO;
import com.taxi.system.dto.DriverProfileDTO;
import com.taxi.system.entity.Driver;
import com.taxi.system.entity.Orders;
import com.taxi.system.entity.Settlement;
import com.taxi.system.service.DriverService;
import com.taxi.system.service.OrdersService;
import com.taxi.system.service.SettlementService;
import com.taxi.system.service.VehicleService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class BusinessController {

    @Autowired
    private DriverService driverService;

    // ========== 司机端接口 ==========

    // 1. 司机提交认证资料
    @PostMapping("/driver/submitProfile")
    public Result<String> submitProfile(@Validated @RequestBody DriverProfileDTO dto) {
        driverService.submitProfile(dto);
        return Result.success("资料提交成功，请等待管理员审核");
    }

    // 2. 查询司机自己的档案状态
    @GetMapping("/driver/myProfile")
    public Result<Driver> getMyProfile(@RequestParam Integer userId) {
        Driver driver = driverService.getDriverByUserId(userId);
        return Result.success(driver);
    }

    // ========== 管理员端接口 ==========

    // 3. 管理员获取待审核司机列表
    @GetMapping("/admin/pendingDrivers")
    public Result<List<Driver>> getPendingDrivers() {
        return Result.success(driverService.getPendingDrivers());
    }

    // 4. 管理员审核司机
    @PostMapping("/admin/auditDriver")
    public Result<String> auditDriver(@Validated @RequestBody AuditDTO dto) {
        driverService.auditDriver(dto);
        return Result.success("审核操作完成");
    }

    @Autowired
    private OrdersService ordersService;

    // ========== 订单管理模块 ==========

    // 5. 调度员创建新订单
    @PostMapping("/admin/createOrder")
    public Result<String> createOrder(@RequestBody Orders orders) {
        ordersService.createOrder(orders);
        return Result.success("派发订单成功");
    }

    // 6. 司机查询抢单大厅
    @GetMapping("/driver/pendingOrders")
    public Result<List<Orders>> getPendingOrders() {
        return Result.success(ordersService.getPendingOrders());
    }

    // 7. 司机抢单 (高并发加锁测试)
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

    // 8. 管理员：绑定司机与车辆
    @PostMapping("/admin/bindVehicle")
    public Result<String> bindVehicle(Integer vehicleId, Integer driverId) {
        vehicleService.bindDriver(vehicleId, driverId);
        return Result.success("车辆绑定成功");
    }

    // 9. 司机：开始行程
    @PostMapping("/driver/startTrip")
    public Result<String> startTrip(Integer orderId) {
        ordersService.startTrip(orderId);
        return Result.success("行程已开始，请注意安全驾驶");
    }

    // 10. 司机：结束行程 (传入里程和时长)
    @PostMapping("/driver/endTrip")
    public Result<String> endTrip(Integer orderId, Double distance, Integer duration) {
        ordersService.endTrip(orderId, distance, duration);
        return Result.success("行程结束，账单已生成");
    }
    @Autowired
    private SettlementService settlementService;

    // ========== 财务管理模块 ==========

    // 11. 财务人员：一键生成结算单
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

    // 12. 财务人员：获取所有结算账单
    @GetMapping("/finance/settlements")
    public Result<List<Settlement>> getSettlements() {
        return Result.success(settlementService.getAllSettlements());
    }
}