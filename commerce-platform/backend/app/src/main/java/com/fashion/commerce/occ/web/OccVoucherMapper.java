package com.fashion.commerce.occ.web;

import com.fashion.commerce.promotion.api.VoucherService;

/** One place that turns a voucher into its OOTB shape, shared by both controllers. */
final class OccVoucherMapper {

    private OccVoucherMapper() {
    }

    static OccDtos.Voucher view(VoucherService.VoucherView v, String currency) {
        return new OccDtos.Voucher(v.code(), v.voucherCode(), v.name(), v.description(),
            OccCartMapper.price(v.value(), currency), v.valueString(), v.freeShipping(),
            OccCartMapper.price(v.appliedValue(), currency));
    }
}
