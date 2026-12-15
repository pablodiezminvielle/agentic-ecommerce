package com.agenticecommerce.orders.config;

import com.agenticecommerce.orders.application.CreateOrder;
import com.agenticecommerce.orders.application.GetOrder;
import com.agenticecommerce.orders.application.OrderRepository;
import com.agenticecommerce.orders.domain.Money;
import java.time.Clock;
import java.util.Currency;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrderConfiguration {

    @Bean
    CreateOrder createOrder(OrderRepository repository, @Value("${orders.currency:USD}") String currencyCode) {
        Currency currency = Currency.getInstance(currencyCode);
        Money.minorDigits(currency);
        return new CreateOrder(repository, currency, Clock.systemUTC(), UUID::randomUUID);
    }

    @Bean
    GetOrder getOrder(OrderRepository repository) {
        return new GetOrder(repository);
    }
}
