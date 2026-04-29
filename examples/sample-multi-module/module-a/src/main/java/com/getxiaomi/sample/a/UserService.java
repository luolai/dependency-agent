package com.getxiaomi.sample.a;

import com.alibaba.fastjson.JSON;
import com.google.common.collect.ImmutableMap;

import java.util.Map;

public class UserService {

    public String describe(String name, int age) {
        Map<String, Object> data = ImmutableMap.of("name", name, "age", age);
        return JSON.toJSONString(data);
    }
}
