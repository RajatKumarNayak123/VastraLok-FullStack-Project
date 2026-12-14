
package com.shopzone.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shopzone.entity.Order;
import com.shopzone.entity.OrderItem;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Service
public class EmailService {

    @Value("${APPS_SCRIPT_URL}")
    private String appsScriptUrl;

    @Value("${API_SECRET}")
    private String apiSecret;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public EmailService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    // Common Google Apps Script email sender
    private void sendViaAppsScript(
            String toEmail,
            String subject,
            String body,
            String htmlBody
    ) {
        try {
            Map<String, String> payload = new LinkedHashMap<>();
            payload.put("secret", apiSecret);
            payload.put("to", toEmail);
            payload.put("subject", subject);
            payload.put("body", body);
            payload.put("htmlBody", htmlBody);

            String json = objectMapper.writeValueAsString(payload);

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(appsScriptUrl))
                    .timeout(Duration.ofSeconds(60))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            JsonNode result = objectMapper.readTree(response.body());

            if (!result.path("success").asBoolean(false)) {
                throw new IllegalStateException(
                        "Email service failed: "
                                + result.path("message").asText("Unknown error")
                );
            }

            log.info("Email successfully sent to {}", toEmail);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Email request interrupted", e);

        } catch (Exception e) {
            log.error("Email sending failed for {}", toEmail, e);
            throw new IllegalStateException("Unable to send email", e);
        }
    }

    // Flexible email method
    public void sendEmail(String toEmail, String subject, String body) {
        sendViaAppsScript(toEmail, subject, body, body);
    }

    // Professionally formatted OTP email
    public void sendOtpEmail(String toEmail, String otp, String purpose) {

        String subject = "Your OTP Code for VastraLok Verification";

        String body = "Your OTP for " + purpose + " is: " + otp
                + "\n\nIt will expire in 5 minutes.\n\n"
                + "If you did not request this code, please ignore this email.";

        String html = """
            <html>
            <body style="margin:0;padding:0;background:#f3f5f7;font-family:Arial,Helvetica,sans-serif;">

            <table width="100%%" cellpadding="0" cellspacing="0"
                   style="padding:25px 10px;background:#f3f5f7;">
            <tr>
            <td align="center">

            <table width="100%%" cellpadding="0" cellspacing="0"
                   style="max-width:600px;background:#ffffff;border-radius:10px;overflow:hidden;">

            <tr>
            <td style="background:#139277;padding:28px;text-align:center;">
                <h1 style="margin:0;color:#ffffff;font-size:30px;">VastraLok</h1>
                <p style="margin:8px 0 0;color:#eafff8;font-size:13px;">
                    Fashion Delivered with Care
                </p>
            </td>
            </tr>

            <tr>
            <td style="padding:30px 25px;text-align:center;">

                <h2 style="color:#222;margin:0 0 15px;">
                    Verify Your Account
                </h2>

                <p style="color:#555;font-size:15px;line-height:1.7;">
                    You requested verification for <b>%s</b>.
                    Please use the OTP below to continue.
                </p>

                <div style="background:#f0f8f5;border:1px dashed #139277;
                            border-radius:8px;padding:22px;margin:25px 0;">

                    <p style="margin:0 0 12px;color:#555;font-size:12px;
                              letter-spacing:1px;">
                        YOUR VERIFICATION CODE
                    </p>

                    <h1 style="margin:0;color:#139277;font-size:34px;
                               letter-spacing:8px;">
                        %s
                    </h1>

                </div>

                <p style="color:#d97706;font-size:14px;font-weight:bold;">
                    This OTP expires in 5 minutes.
                </p>

                <p style="color:#777;font-size:13px;line-height:1.7;">
                    For your security, never share this OTP with anyone.
                    If you did not request this code, please ignore this email.
                </p>

            </td>
            </tr>

            <tr>
            <td style="background:#f5f7f6;padding:20px;text-align:center;">
                <p style="margin:0;color:#888;font-size:12px;">
                    Thank you for choosing VastraLok.
                </p>
                <p style="margin:7px 0 0;color:#999;font-size:11px;">
                    &copy; VastraLok Team. All rights reserved.
                </p>
            </td>
            </tr>

            </table>

            </td>
            </tr>
            </table>

            </body>
            </html>
            """.formatted(purpose, otp);

        sendViaAppsScript(toEmail, subject, body, html);
    }

    // Professional Order Confirmation Invoice
    public void sendOrderInvoiceEmail(Order order) {

        if (order == null || order.getEmail() == null) {
            log.error("Order or email missing. Invoice not sent.");
            return;
        }

        try {

            DateTimeFormatter formatter =
                    DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

            String orderDate = order.getOrderDate().format(formatter);

            StringBuilder itemRows = new StringBuilder();
            double grandTotal = 0;

            for (OrderItem item : order.getItems()) {

                double lineTotal = item.getPrice() * item.getQuantity();
                grandTotal += lineTotal;

                itemRows.append("""
                    <tr>
                      <td style="border:1px solid #e5e7eb;padding:12px;text-align:center;">
                        <img src="%s" width="65"
                             style="max-width:65px;height:auto;"/>
                      </td>

                      <td style="border:1px solid #e5e7eb;padding:12px;color:#333;">
                        %s
                      </td>

                      <td style="border:1px solid #e5e7eb;padding:12px;text-align:center;">
                        %d
                      </td>

                      <td style="border:1px solid #e5e7eb;padding:12px;text-align:right;">
                        &#8377;%.2f
                      </td>

                      <td style="border:1px solid #e5e7eb;padding:12px;text-align:right;">
                        &#8377;%.2f
                      </td>
                    </tr>
                    """.formatted(
                        item.getProduct().getImgUrl(),
                        item.getProduct().getName(),
                        item.getQuantity(),
                        item.getPrice(),
                        lineTotal
                ));
            }

            String html = """
                <html>
                <body style="margin:0;padding:0;background:#f3f5f7;
                             font-family:Arial,Helvetica,sans-serif;">

                <table width="100%%" cellpadding="0" cellspacing="0" border="0"
                       style="background:#f3f5f7;padding:25px 10px;">
                <tr>
                <td align="center">

                <table width="100%%" cellpadding="0" cellspacing="0" border="0"
                       style="max-width:700px;background:#ffffff;
                              border-radius:10px;overflow:hidden;">

                <!-- HEADER -->
                <tr>
                <td style="background:#139277;padding:28px 25px;text-align:center;">
                    <h1 style="margin:0;color:#ffffff;font-size:30px;letter-spacing:1px;">
                        VastraLok
                    </h1>
                    <p style="margin:8px 0 0;color:#eafff8;font-size:13px;">
                        Fashion Delivered with Care
                    </p>
                </td>
                </tr>

                <!-- CONFIRMATION -->
                <tr>
                <td style="padding:30px 25px 15px;text-align:center;">

                    <div style="font-size:32px;color:#2e7d32;">
                        &#10004;
                    </div>

                    <h2 style="margin:10px 0;color:#222;font-size:24px;">
                        Order Confirmed!
                    </h2>

                    <p style="margin:0;color:#666;font-size:15px;line-height:1.7;">
                        Hi <b>%s</b>,<br/>
                        Thank you for shopping with <b>VastraLok</b>.
                        Your payment was successful and your order has been confirmed.
                    </p>

                </td>
                </tr>

                <!-- ORDER SUMMARY -->
                <tr>
                <td style="padding:15px 25px;">

                    <table width="100%%" cellpadding="12" cellspacing="0"
                           style="background:#f5faf8;border:1px solid #dceee8;">

                        <tr>
                            <td style="color:#666;font-size:13px;">ORDER ID</td>
                            <td align="right" style="color:#222;font-weight:bold;">
                                #%d
                            </td>
                        </tr>

                        <tr>
                            <td style="color:#666;font-size:13px;">ORDER DATE</td>
                            <td align="right" style="color:#222;">
                                %s
                            </td>
                        </tr>

                        <tr>
                            <td style="color:#666;font-size:13px;">PAYMENT STATUS</td>
                            <td align="right" style="color:#2e7d32;font-weight:bold;">
                                PAID &#10004;
                            </td>
                        </tr>

                    </table>

                </td>
                </tr>

                <!-- PRODUCTS -->
                <tr>
                <td style="padding:15px 25px;">

                    <h3 style="margin:0 0 15px;color:#222;font-size:18px;">
                        Order Items
                    </h3>

                    <table width="100%%" cellpadding="0" cellspacing="0" border="0"
                           style="border-collapse:collapse;font-size:13px;">

                        <tr style="background:#139277;color:#ffffff;">
                            <th style="padding:11px 5px;">Image</th>
                            <th style="padding:11px 5px;">Product</th>
                            <th style="padding:11px 5px;">Qty</th>
                            <th style="padding:11px 5px;">Price</th>
                            <th style="padding:11px 5px;">Total</th>
                        </tr>

                        %s

                    </table>

                </td>
                </tr>

                <!-- DELIVERY ADDRESS -->
                <tr>
                <td style="padding:15px 25px;">

                    <h3 style="margin:0 0 12px;color:#222;font-size:18px;">
                        Delivery Address
                    </h3>

                    <table width="100%%" cellpadding="14" cellspacing="0"
                           style="background:#f8f9fa;border:1px solid #e5e7eb;">

                        <tr>
                            <td style="color:#444;font-size:14px;line-height:1.8;">
                                <b>%s</b><br/>
                                Phone: %s<br/>
                                %s, %s<br/>
                                %s, %s - %s
                            </td>
                        </tr>

                    </table>

                </td>
                </tr>

                <!-- GRAND TOTAL -->
                <tr>
                <td style="padding:15px 25px 25px;">

                    <table width="100%%" cellpadding="16" cellspacing="0"
                           style="background:#eaf6f2;">

                        <tr>
                            <td style="color:#245e4e;font-size:17px;font-weight:bold;">
                                Grand Total
                            </td>

                            <td align="right"
                                style="color:#139277;font-size:23px;font-weight:bold;">
                                &#8377;%.2f
                            </td>
                        </tr>

                    </table>

                </td>
                </tr>

                <!-- FOOTER -->
                <tr>
                <td style="background:#f5f7f6;padding:22px 25px;text-align:center;">

                    <p style="margin:0 0 8px;color:#444;font-size:14px;">
                        Thank you for choosing <b>VastraLok!</b>
                    </p>

                    <p style="margin:0;color:#777;font-size:12px;line-height:1.7;">
                        We will notify you once your order is shipped.
                        <br/>
                        For any assistance, please contact our support team.
                    </p>

                    <hr style="border:0;border-top:1px solid #e2e5e3;margin:18px 0;"/>

                    <p style="margin:0;color:#999;font-size:11px;">
                        &copy; VastraLok Team. All rights reserved.
                    </p>

                </td>
                </tr>

                </table>

                </td>
                </tr>
                </table>

                </body>
                </html>
                """.formatted(
                    order.getName(),
                    order.getId(),
                    orderDate,
                    itemRows.toString(),
                    order.getName(),
                    order.getPhone(),
                    order.getStreet(),
                    order.getTown(),
                    order.getDist(),
                    order.getState(),
                    order.getPincode(),
                    grandTotal
            );

            sendViaAppsScript(
                    order.getEmail(),
                    "Order Confirmed | VastraLok",
                    "Your VastraLok order has been confirmed. Order ID: "
                            + order.getId(),
                    html
            );

            log.info("Invoice email sent for Order ID {}", order.getId());

        } catch (Exception e) {
            log.error("Invoice email failed for Order ID {}", order.getId(), e);
        }
    }
}
