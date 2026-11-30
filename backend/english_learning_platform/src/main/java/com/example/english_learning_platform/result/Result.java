package com.example.english_learning_platform.result;

import lombok.Data;

import java.io.Serializable;

@Data
public class Result<T> implements Serializable {
    private int code;
    private String message;
    private T data;

    public static <T> Result<T> success(){
        Result<T> result=new Result<>();
        result.setCode(200);
        result.setMessage("success");
        return result;
    }

    public static <T> Result<T> success(T t){
        Result<T> result=new Result<>();
        result.setCode(200);
        result.setMessage("success");
        result.setData(t);
        return result;
    }

    public static <T> Result<T> error(String msg){
        Result<T> result=new Result<>();
        result.setMessage(msg);
        result.setCode(500);
        return result;
    }
}
