package com.taxi.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.taxi.system.entity.Orders;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface OrdersMapper extends BaseMapper<Orders> {

    // 使用 FOR UPDATE 加上 X锁（排他锁），防止并发抢单
    @Select("SELECT * FROM orders WHERE order_id = #{orderId} FOR UPDATE")
    Orders selectForUpdate(Integer orderId);
}