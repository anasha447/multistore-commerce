package com.ecommerce.store.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;

/** Event listeners run on Boot's task executor. A failure is logged by kind only: a mail server's message may quote an address. */
@Configuration
@EnableAsync
@Slf4j
class AsyncConfig implements AsyncConfigurer {

	@Override
	public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
		return (ex, method, params) -> log.warn("{} failed: {}", method.getName(), ex.getClass().getSimpleName());
	}

}
