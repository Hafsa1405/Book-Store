package com.example.bookstore.service.impl;

import com.example.bookstore.dto.order.CheckoutRequest;
import com.example.bookstore.entity.Cart;
import com.example.bookstore.entity.CartItem;
import com.example.bookstore.service.RequestHashService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Comparator;
import java.util.HexFormat;

@Service
public class RequestHashServiceImpl implements RequestHashService {

    @Override
    public String generateHash(CheckoutRequest request, Cart cart) {

        StringBuilder requestData = new StringBuilder();

        requestData.append(request.paymentMethod());

        cart.getItems().stream()
                .sorted(Comparator.comparing(
                        item -> item.getBook().getId()
                ))
                .forEach(item -> appendCartItem(requestData, item));

        return calculateSha256(requestData.toString());
    }

    private void appendCartItem(
            StringBuilder requestData,
            CartItem item) {

        requestData.append("|")
                .append(item.getBook().getId())
                .append(":")
                .append(item.getQuantity());
    }

    private String calculateSha256(String data) {

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    data.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(
                    "Unable to generate request hash",
                    exception
            );
        }
    }
}