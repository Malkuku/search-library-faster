package com.kat.common.domain.enums;

import com.baomidou.mybatisplus.annotation.IEnum;

import java.io.Serializable;

public interface BaseEnum<T extends Serializable> extends IEnum<T> {
    String getDesc();
}
