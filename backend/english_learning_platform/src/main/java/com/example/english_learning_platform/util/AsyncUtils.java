package com.example.english_learning_platform.util;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

/**
 * 并发查询结果归并工具。
 *
 * CompletableFuture.join() 会把任务内部抛出的异常统一包成 CompletionException（unchecked）。
 * 直接 join 会让上层拿到的是 CompletionException 而非原始业务/持久化异常，异常语义与串行版本不一致。
 * 这里解包：原始是 RuntimeException / Error 就原样抛出，保持异常传播与串行版完全一致。
 */
public final class AsyncUtils {

    private AsyncUtils() {
    }

    public static <T> T get(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw e;
        }
    }
}
