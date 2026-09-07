package com.fashion.commerce.sales.domain;

import com.fashion.commerce.sales.api.FulfilmentProcessService;
import com.fashion.commerce.sales.api.FulfilmentSignal;
import com.fashion.commerce.sales.api.OrderAdminService;
import com.fashion.commerce.sales.persistence.CustomerOrderRepository;
import com.fashion.commerce.sales.persistence.FulfilmentProcessRepository;
import com.fashion.commerce.shared.error.BusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
class DefaultOrderAdminService implements OrderAdminService {

    private final CustomerOrderRepository orders;
    private final FulfilmentProcessRepository processes;
    private final FulfilmentProcessService fulfilment;

    DefaultOrderAdminService(CustomerOrderRepository orders, FulfilmentProcessRepository processes,
                             FulfilmentProcessService fulfilment) {
        this.orders = orders;
        this.processes = processes;
        this.fulfilment = fulfilment;
    }

    @Override
    @Transactional
    public void cancel(UUID orderId) {
        CustomerOrder order = orders.findById(orderId)
            .orElseThrow(() -> BusinessException.notFound("Order", orderId));
        FulfilmentProcess process = processes.findByOrderId(orderId)
            .orElseThrow(() -> BusinessException.notFound("FulfilmentProcess", orderId));

        // A fresh key each call: a retry after a genuine cancellation should
        // hit the transition table's own rejection (already CANCELLED accepts
        // nothing), not be silently deduped into looking like success.
        fulfilment.signal(process.getId(), FulfilmentSignal.of("CANCELLED", UUID.randomUUID().toString()));
        order.cancel();
    }
}
