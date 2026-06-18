package com.ecommerce.orderservice.service;


import com.ecommerce.orderservice.dto.*;
import com.ecommerce.orderservice.entity.Order;
import com.ecommerce.orderservice.entity.OrderItem;
import com.ecommerce.orderservice.entity.OrderStatus;
import com.ecommerce.orderservice.exception.CartNotFoundException;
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
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final RestTemplate restTemplate;
    private final OrderRepository orderRepository;

    @Transactional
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


    @Transactional
    public void checkOut(CheckoutRequest checkoutRequest) {
        CartResponse cartResponse;
        try {
             cartResponse =restTemplate.getForObject("http://localhost:8083/api/cart/" + checkoutRequest.userEmail(),
                    CartResponse.class);
        }catch (HttpClientErrorException.NotFound ex){
            throw new CartNotFoundException("Cart not Found");
        }
        if(cartResponse==null || cartResponse.cartItemResposneList().isEmpty()){
            throw new CartNotFoundException("Cart is Empty");
        }

        Order order= new Order();
        order.setCreatedAt(LocalDateTime.now());
        order.setStatus(OrderStatus.CREATED);

        for(CartItemResponse cartItemResponse:cartResponse.cartItemResposneList()){
            ProductResponse productResponse;

            try {
                 productResponse =
                        restTemplate.getForObject(
                                "http://localhost:8081/api/products/"
                                        + cartItemResponse.productId(),
                                ProductResponse.class);

            } catch (HttpClientErrorException.NotFound ex) {
                throw new ProductNotFoundException("Product Not Found");
            }
            restTemplate.put(
                    "http://localhost:8081/api/products/"
                            + cartItemResponse.productId()
                            + "/reduceStock?quantity="
                            + cartItemResponse.quantity(),
                    null
            );


            OrderItem orderItem=new OrderItem();
            orderItem.setQuantity(cartItemResponse.quantity());
            orderItem.setPriceAtPurchase(cartItemResponse.priceAtPurchase());
            orderItem.setProductId(cartItemResponse.productId());
            orderItem.setOrder(order);
            order.getItems().add(orderItem);


        }

        double totalAmount= order.getItems().stream()
                .mapToDouble(i->i.getPriceAtPurchase()*i.getQuantity()).sum();
        order.setTotalAmount(totalAmount);

        orderRepository.save(order);
        restTemplate.delete(
                "http://localhost:8083/api/cart/"
                        + checkoutRequest.userEmail()
        );


    }
}
