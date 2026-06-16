package com.ecommerce.orderservice.service;


import com.ecommerce.orderservice.dto.CreateOrderRequest;
import com.ecommerce.orderservice.dto.OrderHistoryResponse;
import com.ecommerce.orderservice.dto.ProductResponse;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderItem;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.exception.InsufficientStockException;
import com.ecommerce.orderservice.exception.ProductNotFoundException;
import com.ecommerce.orderservice.repository.OrderRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final RestTemplate restTemplate;
    private final OrderRepository orderRepository;

    public Order createOrder(CreateOrderRequest request){

        Order order = new Order();

        ProductResponse product =
                restTemplate.getForObject(
                        "http://localhost:8081/api/products/" +
                                request.productId(),
                        ProductResponse.class
                );
        if(product==null) {
            throw  new ProductNotFoundException("Product not found");
        }
        if(product.quantity() < request.quantity()){
            throw new InsufficientStockException("Insufficient stock");
        }
        order.setCreatedAt(LocalDateTime.now());
        order.setStatus(OrderStatus.CREATED);

        OrderItem item = new OrderItem();

        item.setProductId(request.productId());
        item.setQuantity(request.quantity());

        item.setPriceAtPurchase(product.price());

        item.setOrder(order);

        order.getItems().add(item);

        order.setTotalAmount(
                item.getPriceAtPurchase() * item.getQuantity()
        );

        Order orderOutput= orderRepository.save(order);

        restTemplate.put(
                "http://localhost:8081/api/products/"
                        + request.productId()
                        + "/reduceStock?quantity="
                        + request.quantity(),
                null
        );
        return orderOutput;
    }




}
