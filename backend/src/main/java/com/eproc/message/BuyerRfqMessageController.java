package com.eproc.message;

import com.eproc.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/buyer/rfqs/{rfqId}")
public class BuyerRfqMessageController {

    private final RfqMessageService messageService;

    public BuyerRfqMessageController(RfqMessageService messageService) {
        this.messageService = messageService;
    }

    @GetMapping("/message-threads")
    public List<BuyerMessageThreadSummaryResponse> listThreads(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId) {
        return messageService.listBuyerThreads(principal, rfqId);
    }

    @GetMapping("/messages")
    public List<RfqMessageResponse> listMessages(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @RequestParam Long supplierOrgId) {
        return messageService.listBuyerMessages(principal, rfqId, supplierOrgId);
    }

    @PostMapping("/messages")
    public ResponseEntity<RfqMessageResponse> sendMessage(
            @AuthenticationPrincipal UserPrincipal principal,
            @PathVariable Long rfqId,
            @Valid @RequestBody BuyerSendMessageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.sendBuyerMessage(principal, rfqId, request));
    }
}
