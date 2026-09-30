# Phase 1 — Full Extension Registry (Structural Inventory)

Repo root: `/Users/BEHERAK@tbdir.net/Documents/dtna-scc-setup/CXCOMCL2211/hybris`

Method: mechanically parsed every `extensioninfo.xml` under `bin/platform/ext`, `bin/modules/**`, and `bin/custom` (resolved through its symlink with `find -L`). No Java source was read; all figures come from `find`/`grep -c` counts (itemtypes = `grep -c "<itemtype"` in `resources/*items.xml`, spring beans = `grep -c "<bean"` in `*spring.xml`, web = presence of `<webmodule>` in extensioninfo.xml, storefront-addon = presence of an `acceleratoraddon/` folder, backoffice = presence of a `backoffice/` folder). `extensioninfo.xml` in this codebase carries no `<description>` element anywhere (confirmed via `grep -l "<description"` across all 447 files, zero hits), so the Description column is `-` throughout; category-level one-liners in the closing section were inferred from extension names and `<requires-extension>` chains only.

## 1. Summary

The repository contains **447 extensions** total: 21 in `bin/platform/ext` (the raw SAP Commerce platform core), 386 across 68 thematic subdirectories of `bin/modules/` (the SAP-delivered accelerator/module suite — B2B, B2C, CMS, personalization, search, subscriptions, configurator, China localization, marketplace, etc.), and 40 in `bin/custom` (DTNA/Daimler-specific customizations, reached through a symlink, split across a flat top level plus `daimler/`, `multicountry/`, `commerce-db-sync/`, and `resilience4y/` subfolders). That's **407 out-of-the-box SAP extensions (91%) vs. 40 custom DTNA extensions (9%)** by count — though the custom layer is disproportionately heavy: `daimlercore` alone defines 341 item types and 1,320 Spring beans, and `daimlerfacades`/`daimlerintegration` each carry 800–1,900 java files, dwarfing most individual OOTB modules. Across the full inventory: 49 extensions expose a webroot, 70 are storefront `acceleratoraddon`s, 62 ship a `backoffice` folder, and there are roughly 26,800 Java files in total. The modules break into **44 thematic groups** below, organized by their actual `bin/modules/<theme>/` (or `bin/custom/<theme>/`) directory groupings.

## 2. Extension tables by thematic group

### Core Platform (SAP OOTB Foundation) — bin/platform/ext

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
advancedsavedquery | - | catalog | 7 | - | N | N | N | 1
authorizationserver | - | oauth2commons | 2 | 40 | Y | N | N | 71
catalog | - | validation | 65 | - | N | N | N | 50
comments | - | catalog | 10 | 3 | N | N | N | 5
commons | - | - | 15 | - | N | N | N | 5
core | - | - | 94 | 615 | N | N | N | 994
deliveryzone | - | - | 4 | - | N | N | N | 3
europe1 | - | catalog | 12 | 16 | N | N | N | 33
hac | - | platformservices | - | 42 | Y | N | N | 30
impex | - | processing | 17 | 34 | N | N | N | 82
maintenanceweb | - | core | - | - | Y | N | N | 0
mediaweb | - | core | - | - | Y | N | N | 10
oauth2commons | - | platformservices | 6 | 17 | N | N | N | 8
paymentstandard | - | - | 3 | - | N | N | N | 1
platformservices | - | europe1, deliveryzone, paymentstandard | - | 360 | N | N | N | 776
processing | - | commons, scripting | 56 | 134 | Y | N | N | 205
resourceserver | - | oauth2commons | 1 | 13 | Y | N | N | 16
scripting | - | - | 2 | 37 | N | N | N | 21
testweb | - | core | - | - | Y | N | N | 5
validation | - | impex | 25 | 59 | N | N | N | 74
workflow | - | catalog, platformservices | 15 | 48 | N | N | N | 55

### Core Platform Modules (Cloud / Patches / SSO / Embedded Server) — bin/modules/platform

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
adminapi | - | cms | 1 | 1 | Y | N | N | 0
alluicommons | - | - | 3 | 3 | N | N | N | 2
auditreportservices | - | - | 5 | 8 | N | N | N | 7
azurecloud | - | cms | 2 | 5 | N | N | N | 5
azuredtu | - | - | - | 6 | N | N | N | 15
bdcintegration | - | deltadetection, azurecloud | 3 | 110 | N | N | N | 0
deltadetection | - | cms | 8 | 11 | N | N | N | 13
embeddedserver | - | cms | 2 | 6 | Y | N | N | 1
groovynature | - | - | 2 | 5 | Y | N | N | 7
ldap | - | - | 10 | 10 | N | N | N | 0
mediaconversion | - | - | 10 | 35 | Y | N | N | 29
patches | - | groovynature | 3 | 20 | N | N | N | 4
patchesdemo | - | patches | 1 | 8 | N | N | N | 16
samlsinglesignon | - | cms | 2 | 10 | Y | N | N | 17
springintegrationlibs | - | - | - | - | N | N | N | 0
tomcatembeddedserver | - | cms, embeddedserver | 2 | 6 | Y | N | N | 1
y2ysync | - | deltadetection | 10 | 36 | Y | N | N | 31
ydocumentcart | - | cms | 2 | 21 | N | N | N | 65
yempty | - | cms | 2 | 7 | Y | N | N | 8
yhacext | - | cms | 2 | 6 | N | N | N | 5
yvoid | - | - | - | 1 | N | N | N | 1

### Core Accelerator & Storefront Framework

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
acceleratorbackoffice | - | backoffice, acceleratorcms, commerceservicesbackoffice | 2 | 7 | N | N | Y | 0
acceleratorcms | - | cms2lib, acceleratorservices | 58 | 27 | N | N | N | 164
acceleratorfacades | - | acceleratorcms, commercefacades, cmsfacades | - | 104 | N | N | N | 111
acceleratorocc | - | acceleratorfacades, commercewebservices | 1 | 10 | N | N | N | 26
acceleratorservices | - | cms2, commerceservices, ticketsystem, springintegrationlibs | 30 | 206 | Y | N | N | 476
acceleratorstorefrontcommons | - | acceleratorfacades | 2 | - | N | N | N | 124
acceleratorwebservicesaddon | - | addonsupport, acceleratorfacades, commercewebservicescommons | 1 | 10 | N | Y | N | 26
addonsupport | - | cms, acceleratorfacades | 2 | 19 | N | N | N | 50
yacceleratorbackoffice | - | acceleratorbackoffice, yacceleratorcore | 2 | 7 | N | N | Y | 4
yacceleratorcore | - | acceleratorcms | 5 | 98 | N | N | N | 66
yacceleratorfacades | - | acceleratorfacades, yacceleratorcore | - | 27 | N | N | N | 23
yacceleratorfulfilmentprocess | - | acceleratorservices, ticketsystem | 2 | 15 | N | N | N | 118
yacceleratorinitialdata | - | yacceleratorcore | - | 2 | N | N | N | 2
yacceleratorstorefront | - | acceleratorstorefrontcommons, yacceleratorfacades | - | - | Y | N | N | 304
yacceleratortest | - | yacceleratorfacades, electronicsstore, apparelstore | - | 3 | N | N | N | 3
yaddon | - | addonsupport | 2 | 4 | N | Y | N | 6

### Base Commerce (incl. Promotions & Voucher)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
basecommerce | - | apiregistryservices | 59 | 142 | N | N | N | 88
basecommercebackoffice | - | cms, basecommerce, apiregistrybackoffice | - | 3 | N | N | Y | 1
customerreview | - | - | 3 | 4 | N | N | N | 5
payment | - | basecommerce | 5 | 15 | N | N | N | 20
promotions | - | voucher | 40 | 10 | N | N | N | 26
promotionsbackoffice | - | cms, promotions, voucherbackoffice | 2 | 4 | N | N | Y | 10
voucher | - | - | 16 | 5 | N | N | N | 10
voucherbackoffice | - | cms, voucher, backoffice, platformbackoffice | 2 | 10 | N | N | Y | 5

### Commerce Services & OCC Web Services

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
commercefacades | - | commerceservices | - | 402 | N | N | N | 443
commerceservices | - | auditreportservices, basecommerce, customerreview, payment, promotions, solrfacetsearch, searchservices | 49 | 323 | N | N | N | 889
commerceservicesbackoffice | - | commerceservices, basecommercebackoffice, promotionsbackoffice, solrfacetsearchbackoffice, searchbackoffice | 2 | 17 | N | N | Y | 4
commercewebservices | - | commercefacades, commercewebservicescommons, ordermanagementfacades | 1 | 45 | Y | N | N | 244
commercewebservicescommons | - | commerceservices, webservicescommons | 6 | 16 | N | N | N | 54
commercewebservicestests | - | commercewebservices, cms2 | 2 | 7 | N | N | N | 16
ycommercewebservices | - | commercefacades, commercewebservicescommons, ordermanagementfacades | 1 | 45 | Y | N | N | 245
ycommercewebservicestest | - | ycommercewebservices, cms2 | 2 | 7 | N | N | N | 16
yocc | - | commercewebservices | 2 | 1 | N | N | N | 3
yoccaddon | - | addonsupport, commercewebservicescommons | 2 | 4 | N | Y | N | 5
yocctests | - | commercewebservicestests | 2 | 1 | N | N | N | 3

### Web Services Commons

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
permissionsfacades | - | - | 1 | 10 | N | N | N | 2
permissionswebservices | - | webservicescommons, permissionsfacades, groovynature | 2 | 1 | Y | N | N | 3
swaggerintegration | - | webservicescommons | 0 | 1 | N | N | N | 24
webservicescommons | - | tomcatembeddedserver, platformservices | 0 | 49 | N | N | N | 44
ywebservices | - | webservicescommons | 2 | 16 | Y | N | N | 19

### Rule Engine & Promotion Engine

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
droolsruleengineservices | - | ruleengineservices | 0 | 21 | N | N | N | 17
ordercalculation | - | - | 1 | 4 | N | N | N | 12
promotionenginebackoffice | - | promotionsbackoffice, promotionengineservices, ruleenginebackoffice | 2 | 14 | N | N | Y | 14
promotionengineservices | - | droolsruleengineservices, ruledefinitions, promotions | 19 | 70 | N | N | N | 48
rulebuilderbackoffice | - | ruleenginebackoffice | 0 | 8 | N | N | Y | 24
ruledefinitions | - | ruleengineservices | 1 | 29 | N | N | N | 9
ruleengine | - | - | 11 | 70 | N | N | N | 50
ruleenginebackoffice | - | platformbackoffice, ruleengineservices | 2 | 36 | N | N | Y | 59
ruleengineservices | - | basecommerce, ordercalculation, ruleengine | 19 | 116 | N | N | N | 135

### Timed-Access Promotion Engine

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
timedaccesspromotionengineaddon | - | addonsupport, timedaccesspromotionenginefacades, acceleratorstorefrontcommons | 2 | 4 | N | Y | N | 6
timedaccesspromotionenginebackoffice | - | backoffice, timedaccesspromotionengineservices | 2 | 9 | N | N | Y | 4
timedaccesspromotionenginefacades | - | commercewebservicescommons, timedaccesspromotionengineservices, couponfacades | 2 | 4 | N | N | N | 2
timedaccesspromotionengineocc | - | timedaccesspromotionenginefacades | 1 | 1 | N | N | N | 3
timedaccesspromotionengineoccaddon | - | addonsupport, timedaccesspromotionenginefacades | 1 | 4 | N | Y | N | 3
timedaccesspromotionenginesamplesaddon | - | promotionenginesamplesaddon | 2 | 4 | N | N | N | 2
timedaccesspromotionengineservices | - | couponservices, acceleratorservices | 4 | 13 | N | N | N | 7

### Coupons (General & Customer)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
couponbackoffice | - | cms, promotionenginebackoffice, couponservices | 2 | 11 | N | N | Y | 12
couponfacades | - | commercefacades, couponservices | 2 | 9 | N | N | N | 5
couponservices | - | commerceservices, promotionengineservices | 10 | 52 | N | N | N | 41
couponwebservices | - | commercewebservicescommons, couponservices | 1 | 24 | Y | N | N | 12
customercouponaddon | - | addonsupport, customercouponfacades, assistedservicepromotionfacades, acceleratorstorefrontcommons | 1 | 4 | N | Y | N | 8
customercouponbackoffice | - | cms, backoffice, customercouponservices | 2 | 5 | N | N | Y | 5
customercouponfacades | - | acceleratorfacades, customercouponservices, couponfacades, notificationfacades | 1 | 14 | N | N | N | 5
customercouponocc | - | commercewebservicescommons, customercouponfacades | 1 | 1 | N | N | N | 9
customercouponoccaddon | - | addonsupport, commercewebservicescommons, customercouponfacades | 1 | 4 | N | Y | N | 7
customercouponsamplesaddon | - | promotionenginesamplesaddon | 1 | 4 | N | Y | N | 4
customercouponservices | - | acceleratorservices, couponservices, notificationservices | 4 | 29 | N | N | N | 9
promotionenginesamplesaddon | - | addonsupport, couponservices | 2 | 4 | N | N | N | 2

### B2B Commerce & Accelerator

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
accountsummaryaddon | - | cms, b2bacceleratorfacades, acceleratorstorefrontcommons, cms2, addonsupport | 3 | 4 | Y | Y | N | 15
b2bacceleratoraddon | - | b2bacceleratorfacades, acceleratorstorefrontcommons, addonsupport | - | 42 | N | Y | N | 75
b2bacceleratorbackoffice | - | backoffice | 2 | 7 | N | N | Y | 1
b2bacceleratorfacades | - | acceleratorfacades, b2bapprovalprocessfacades, b2bacceleratorservices | - | 91 | N | N | N | 138
b2bacceleratorservices | - | acceleratorcms, b2bapprovalprocess, cms2 | 13 | 77 | N | N | N | 176
b2bapprovalprocess | - | b2bcommerce | 13 | 89 | N | N | N | 184
b2bapprovalprocessfacades | - | b2bapprovalprocess, b2bcommercefacades | 2 | 24 | N | N | N | 34
b2bcommerce | - | commerceservices | 21 | 57 | N | N | N | 170
b2bcommercebackoffice | - | cms, commerceservicesbackoffice, b2bcommerce, b2bapprovalprocess | 2 | 9 | N | N | Y | 0
b2bcommercefacades | - | b2bcommerce, commercefacades | 2 | 42 | N | N | N | 56
b2bocc | - | b2bwebservicescommons, b2bacceleratorfacades, assistedservicefacades, commercewebservices | 1 | 10 | N | N | N | 113
b2boccaddon | - | b2bwebservicescommons, b2bacceleratorfacades, assistedservicefacades, addonsupport | 1 | 10 | N | Y | N | 111
b2bocctests | - | b2bocc, commercewebservicestests, couponfacades | 1 | 5 | N | N | N | 5
b2bwebservicescommons | - | b2bacceleratorfacades, commercewebservicescommons | 1 | 3 | N | N | N | 3
commerceorgaddon | - | addonsupport, acceleratorstorefrontcommons, b2bapprovalprocessfacades | 2 | 5 | N | Y | N | 29
commerceorgsamplesaddon | - | addonsupport | 2 | 4 | N | Y | N | 6
powertoolsstore | - | b2bacceleratorservices | 2 | 11 | N | N | N | 6
savedorderforms | - | commercefacades | 3 | 8 | N | N | N | 15
savedorderformsocc | - | commercewebservicescommons, savedorderforms | 1 | 1 | N | N | N | 5
savedorderformsoccaddon | - | addonsupport, commercewebservicescommons, savedorderforms | 1 | 4 | N | Y | N | 5

### B2B Punchout

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
b2bpunchout | - | b2bacceleratorfacades, b2bcommerce | 7 | 51 | N | N | N | 750
b2bpunchoutaddon | - | addonsupport, b2bpunchout, acceleratorstorefrontcommons | 0 | 2 | N | Y | N | 18
b2bpunchoutbackoffice | - | backoffice, b2bcommercebackoffice, b2bpunchout | - | 2 | N | N | Y | 0
b2bpunchoutocc | - | commercewebservices, b2bpunchout | - | 1 | N | N | N | 12
b2bpunchoutocctests | - | commercewebservicestests, b2bpunchoutocc | - | 2 | N | N | N | 3

### Order Management & Warehousing

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
b2bordermanagementfacades | - | cms, ordermanagementfacades, b2bcommercefacades | 2 | 4 | N | N | N | 6
b2bordermanagementwebservices | - | b2bordermanagementfacades, ordermanagementwebservices | 0 | 1 | Y | N | N | 3
ordermanagementaddon | - | addonsupport | 2 | 5 | N | Y | N | 6
ordermanagementfacades | - | cms, commercefacades | 2 | 61 | N | N | N | 40
ordermanagementwebservices | - | webservicescommons, commercewebservicescommons, ordermanagementfacades | - | 5 | Y | N | N | 18
orderselfserviceaddon | - | addonsupport, ordermanagementfacades, acceleratorstorefrontcommons | 4 | 4 | N | Y | N | 15
warehousing | - | consignmenttrackingservices | 30 | 149 | N | N | N | 246
warehousingbackoffice | - | warehousingfacades, customersupportbackoffice | 2 | 23 | N | N | Y | 11
warehousingfacades | - | cms, warehousing, ordermanagementfacades, acceleratorfacades | 2 | 45 | N | N | N | 56
warehousingwebservices | - | warehousingfacades, ordermanagementwebservices | 2 | 1 | Y | N | N | 27
yacceleratorordermanagement | - | acceleratorservices, warehousing | 2 | 15 | N | N | N | 99

### Consignment Tracking

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
consignmenttrackingaddon | - | addonsupport, consignmenttrackingfacades, acceleratorstorefrontcommons | 2 | 4 | N | Y | N | 7
consignmenttrackingbackoffice | - | cms, backoffice, consignmenttrackingservices | 2 | 8 | N | N | Y | 0
consignmenttrackingfacades | - | consignmenttrackingservices, commercefacades | 2 | 6 | N | N | N | 9
consignmenttrackingmock | - | cms, consignmenttrackingservices | 2 | 5 | N | N | N | 5
consignmenttrackingocc | - | acceleratorfacades, commercewebservicescommons, consignmenttrackingfacades | 1 | 1 | N | N | N | 7
consignmenttrackingoccaddon | - | addonsupport, commercewebservicescommons, consignmenttrackingfacades | 2 | 4 | N | Y | N | 7
consignmenttrackingocctests | - | commercewebservicestests, consignmenttrackingocc | 2 | 2 | N | N | N | 3
consignmenttrackingservices | - | acceleratorservices | 4 | 6 | N | N | N | 17

### Selective Cart & Stock Notification

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
selectivecartaddon | - | addonsupport, selectivecartfacades, acceleratorstorefrontcommons | 2 | 5 | N | Y | N | 10
selectivecartfacades | - | selectivecartservices, acceleratorfacades, commercefacades, commercewebservicescommons | 2 | 14 | N | N | N | 19
selectivecartservices | - | wishlist, commerceservices | 4 | 6 | N | N | N | 12
selectivecartsplitlistaddon | - | addonsupport, selectivecartfacades, acceleratorstorefrontcommons | 2 | 8 | N | Y | N | 11
stocknotificationaddon | - | addonsupport, acceleratorstorefrontcommons, stocknotificationfacades | 1 | 4 | N | Y | N | 9
stocknotificationfacades | - | stocknotificationservices, notificationfacades, customerinterestsfacades | 1 | 5 | N | N | N | 8
stocknotificationservices | - | customerinterestsservices, notificationservices | 2 | 16 | N | N | N | 15

### Open Payment Framework (OPF)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
opffacades | - | commercefacades, opfservices | - | 13 | N | N | N | 28
opfservices | - | commerceservices, webhookservices | 4 | 37 | N | N | N | 77

### Integration APIs (Inbound/Outbound/OData/Webhooks)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
inboundservices | - | integrationservices, apiregistryservices | 5 | 45 | N | N | N | 90
integrationbackoffice | - | platformbackoffice, odata2webservices | 2 | 58 | N | N | Y | 224
integrationbackofficetest | - | backoffice, integrationbackoffice, webhookservices | 2 | 6 | N | N | Y | 67
integrationmonitoringbackoffice | - | integrationbackoffice, inboundservices, outboundservices | 2 | 8 | N | N | Y | 5
integrationservices | - | - | 14 | 141 | N | N | N | 443
odata2services | - | inboundservices | 1 | 168 | N | N | N | 398
odata2webservices | - | odata2services, webservicescommons | 2 | 8 | Y | N | N | 33
outboundservices | - | apiregistryservices, integrationservices, odata2services, azurecloud | 3 | 46 | N | N | N | 115
outboundsync | - | deltadetection, outboundservices | 7 | 53 | N | N | N | 109
outboundsyncbackoffice | - | apiregistrybackoffice, integrationbackoffice, outboundsync | 2 | 10 | N | N | Y | 11
webhookbackoffice | - | apiregistrybackoffice, integrationbackoffice, webhookservices | 1 | 8 | N | N | Y | 28
webhookservices | - | outboundservices | 3 | 105 | N | N | N | 153

### Data Hub Adapter

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
datahubadapter | - | datahubclient, dataimportcommons | 2 | 25 | Y | N | N | 74
datahubbackoffice | - | datahubclient, dataimportcommons, platformbackoffice, apiregistryservices | 2 | 89 | N | N | Y | 155
datahubclient | - | webservicescommons | 1 | 1 | N | N | N | 1
dataimportcommons | - | - | 1 | 1 | N | N | N | 20

### Event Tracking, Message Center, API Registry & SAP BTP/Kyma Integration

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
apiregistrybackoffice | - | platformbackoffice, apiregistryservices | 2 | 11 | N | N | Y | 17
apiregistryservices | - | - | 18 | 71 | N | N | N | 166
eventtrackingmodel | - | cms | 2 | 5 | N | N | N | 3
eventtrackingpublisher | - | cms, eventtrackingmodel | 2 | 27 | N | N | N | 17
eventtrackingservices | - | cms, eventtrackingmodel, eventtrackingpublisher | 2 | 43 | N | N | N | 49
eventtrackingwsaddon | - | addonsupport, eventtrackingservices | 2 | 4 | N | Y | N | 10
kymaintegrationbackoffice | - | apiregistrybackoffice, kymaintegrationservices | 2 | 7 | N | N | Y | 3
kymaintegrationservices | - | apiregistryservices | 0 | 42 | N | N | N | 56
messagecentercsfacades | - | cms, messagecentercsservices, commercefacades | 1 | 8 | N | N | N | 8
messagecentercsocc | - | commercewebservicescommons, messagecentercsfacades | 1 | 1 | N | N | N | 9
messagecentercsoccaddon | - | addonsupport, commercewebservicescommons, messagecentercsfacades | 1 | 4 | N | Y | N | 10
messagecentercsservices | - | cms, acceleratorservices | 2 | 4 | N | N | N | 7

### Assisted Services (Customer Service Rep tooling)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
assistedservicecustomerinterestsaddon | - | addonsupport, assistedservicecustomerinterestsfacades | 1 | 4 | N | Y | N | 4
assistedservicecustomerinterestsfacades | - | assistedservicefacades, customerinterestsfacades | 1 | 5 | N | N | N | 5
assistedservicefacades | - | assistedserviceservices, commercefacades | 0 | 54 | N | N | N | 49
assistedservicepromotionaddon | - | assistedservicepromotionfacades, addonsupport | 1 | 4 | N | Y | N | 4
assistedservicepromotionfacades | - | cms, assistedservicefacades, customercouponfacades, couponservices | 1 | 19 | N | N | N | 16
assistedserviceservices | - | commerceservices, ticketsystem | 0 | 15 | N | N | N | 39
assistedservicestorefront | - | addonsupport, assistedservicefacades, cms2, acceleratorstorefrontcommons | 6 | 13 | N | Y | N | 42
assistedservicewebservices | - | commercewebservicescommons, assistedservicepromotionfacades, assistedservicecustomerinterestsfacades | 1 | 4 | Y | N | N | 95
assistedserviceyprofileaddon | - | assistedserviceyprofilefacades, addonsupport | 1 | 22 | N | Y | N | 5
assistedserviceyprofilefacades | - | assistedservicefacades, yaasyprofileconnect | 1 | 13 | N | N | N | 20
yaasyprofileconnect | - | apiregistryservices | 1 | 3 | N | N | N | 6

### Customer Service & Ticketing

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
customersupportbackoffice | - | ticketsystem, ticketsystembackoffice, commerceservicesbackoffice, acceleratorservices | 2 | 45 | N | N | Y | 1
customerticketingaddon | - | addonsupport, acceleratorstorefrontcommons, customerticketingfacades | 0 | 4 | N | Y | N | 7
customerticketingfacades | - | ticketsystem, commercefacades | 0 | 19 | N | N | N | 19
customerticketingocc | - | commercewebservices, customerticketingfacades | - | 1 | N | N | N | 21
customerticketingocctests | - | commercewebservicestests, customerticketingocc | - | 2 | N | N | N | 3
ticketsystem | - | commerceservices | 21 | 34 | N | N | N | 13
ticketsystembackoffice | - | platformbackoffice | 2 | 7 | N | N | Y | 0

### Customer Interests, Notifications & Entitlements

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
customerinterestsaddon | - | addonsupport, customerinterestsfacades, acceleratorstorefrontcommons | 1 | 4 | N | Y | N | 5
customerinterestsfacades | - | customerinterestsservices, acceleratorfacades, notificationfacades | 1 | 13 | N | N | N | 21
customerinterestsocc | - | commercewebservicescommons, customerinterestsfacades, notificationfacades | 1 | 1 | N | N | N | 8
customerinterestsoccaddon | - | addonsupport, commercewebservicescommons, customerinterestsfacades, notificationfacades | 1 | 4 | N | Y | N | 8
customerinterestsocctests | - | commercewebservicestests, customerinterestsocc, stocknotificationservices | 2 | 2 | N | N | N | 3
customerinterestsservices | - | cms, acceleratorservices, notificationservices | 3 | 9 | N | N | N | 23
entitlementbackoffice | - | backoffice, entitlementservices | 2 | 7 | N | N | Y | 4
entitlementfacades | - | commercefacades, entitlementservices | - | 12 | N | N | N | 12
entitlementservices | - | commerceservices | 3 | 12 | N | N | N | 21
notificationaddon | - | addonsupport, notificationfacades, acceleratorstorefrontcommons | 1 | 4 | N | Y | N | 7
notificationfacades | - | notificationservices | 1 | 13 | N | N | N | 21
notificationocc | - | commercewebservicescommons, notificationfacades | 1 | 1 | N | N | N | 8
notificationoccaddon | - | addonsupport, commercewebservicescommons, notificationfacades | 2 | 4 | N | Y | N | 8
notificationocctests | - | commercewebservicestests, notificationocc | 2 | 2 | N | N | N | 3
notificationservices | - | cms, commerceservices | 4 | 20 | N | N | N | 44

### Personalization (Core & yProfile Integration)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
personalizationaddon | - | addonsupport, personalizationfacades, personalizationcms, acceleratorstorefrontcommons | 2 | 8 | N | Y | N | 13
personalizationcms | - | personalizationservices, cms2, cmsfacades, cms2lib, acceleratorcms | 5 | 33 | N | N | N | 23
personalizationcmsbackoffice | - | cms, personalizationcms, personalizationservicesbackoffice | 1 | 3 | N | N | Y | 0
personalizationcmsweb | - | personalizationcms, personalizationwebservices, cms2, cms2lib | 2 | 23 | N | N | N | 9
personalizationfacades | - | personalizationservices | 1 | 106 | N | N | N | 18
personalizationintegration | - | personalizationservices | 3 | 16 | N | N | N | 12
personalizationintegrationbackoffice | - | cms, personalizationintegration, personalizationservicesbackoffice | 1 | 6 | N | N | Y | 0
personalizationsampledataaddon | - | addonsupport, personalizationcms, backoffice | 1 | 4 | N | N | N | 1
personalizationservices | - | cms, platformservices, commerceservices | 22 | 102 | N | N | N | 65
personalizationservicesbackoffice | - | cms, backoffice, commerceservicesbackoffice, personalizationservices | 1 | 8 | N | N | Y | 0
personalizationsmartedit | - | npmancillary, smartedit, smarteditwebservices, personalizationwebservices, personalizationcms, personalizationcmsweb, previewpersonalizat... | 0 | 1 | Y | N | N | 0
personalizationwebservices | - | webservicescommons, personalizationfacades, permissionsfacades | 1 | 7 | Y | N | N | 12
personalizationyprofile | - | personalizationintegration, personalizationintegrationbackoffice, apiregistryservices, profileservices | 3 | 34 | N | N | N | 55
personalizationyprofilesampledataaddon | - | personalizationyprofile, addonsupport | 1 | 4 | N | N | N | 3
previewpersonalizationweb | - | previewwebservices, personalizationcms | 1 | 8 | N | N | N | 2

### Personalization Search

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
personalizationsearch | - | personalizationfacades, adaptivesearch | 2 | 6 | N | N | N | 2
personalizationsearchbackoffice | - | personalizationsearch, personalizationservicesbackoffice | 0 | 3 | N | N | Y | 0
personalizationsearchsamplesaddon | - | personalizationsearch, addonsupport | 2 | 6 | N | N | N | 1
personalizationsearchsmartedit | - | personalizationsmartedit | 0 | 1 | Y | N | N | 1
personalizationsearchweb | - | commerceservices, personalizationsearch, personalizationwebservices | 0 | 12 | N | N | N | 0

### Personalization Promotions

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
personalizationpromotions | - | personalizationservices, promotionengineservices | 2 | 11 | N | N | N | 4
personalizationpromotionsbackoffice | - | cms, personalizationpromotions, personalizationservicesbackoffice | 1 | 3 | N | N | Y | 0
personalizationpromotionssampledataaddon | - | personalizationpromotions, promotionenginesamplesaddon, addonsupport | 1 | 4 | N | N | N | 1
personalizationpromotionssmartedit | - | personalizationsmartedit | 0 | 1 | Y | N | N | 0
personalizationpromotionsweb | - | personalizationpromotions, personalizationwebservices | 1 | 16 | N | N | N | 6

### CDS Merchandising & Profile/Segmentation Integration

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
merchandisingaddon | - | addonsupport, acceleratorstorefrontcommons, apiregistryservices, merchandisingservices | 0 | 4 | N | Y | N | 23
merchandisingcmswebservices | - | apiregistryservices, cmswebservices | 2 | 11 | Y | N | N | 26
merchandisingservices | - | solrfacetsearch, searchservices, apiregistryservices, commerceservices, basecommerce, deltadetection, cms2, acceleratorcms | 11 | 56 | N | N | N | 155
merchandisingservicesbackoffice | - | solrfacetsearchbackoffice, merchandisingservices | 2 | 8 | N | N | Y | 5
merchandisingsmartedit | - | smartedit, smarteditwebservices, smartedittools | 0 | 1 | Y | N | N | 4
merchandisingstorefrontsampledataaddon | - | addonsupport, acceleratorstorefrontcommons | 1 | 4 | N | N | N | 3
profileservices | - | apiregistrybackoffice, commerceservices, commercefacades, cms2, odata2webservices | 5 | 45 | N | N | N | 88
profiletagaddon | - | addonsupport, cms2, profileservices, acceleratorstorefrontcommons | 0 | 4 | N | Y | N | 9

### CMS / Web Content Management System

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
cms2 | - | basecommerce | 47 | 306 | N | N | N | 166
cms2lib | - | cms2 | 8 | 5 | N | N | N | 3
cmsbackoffice | - | backoffice, cms2 | 0 | 3 | N | N | N | 0
cmsfacades | - | cms2lib, commercefacades | 2 | 805 | N | N | N | 997
cmsocc | - | cmsfacades, commercewebservices | 1 | 13 | N | N | N | 63
cmsoccaddon | - | cmsfacades, addonsupport, commercewebservicescommons | 1 | 16 | N | Y | N | 63
cmswebservices | - | webservicescommons, cmsfacades | 1 | 5 | Y | N | N | 118
previewwebservices | - | webservicescommons, cms2 | 1 | 6 | Y | N | N | 5

### SmartEdit

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
cmssmartedit | - | smartedit, acceleratorcms | 0 | 1 | Y | N | N | 4
cmssmarteditwebservices | - | webservicescommons, cmsfacades | 1 | 35 | Y | N | N | 61
smartedit | - | smartedittools, webservicescommons, springintegrationlibs, smarteditwebservices | 1 | 31 | Y | N | N | 29
smarteditaddon | - | smartedit, addonsupport, acceleratorstorefrontcommons | 2 | 8 | N | Y | N | 15
smartedittools | - | npmancillary | - | 1 | N | N | N | 3
smarteditwebservices | - | cmsfacades, webservicescommons, permissionswebservices, alluicommons | 4 | 22 | Y | N | N | 56
ysmarteditmodule | - | smartedittools, smartedit | 0 | 1 | Y | N | N | 4

### Search: Adaptive Search

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
adaptivesearch | - | searchservices | 29 | 168 | N | N | N | 85
adaptivesearchbackoffice | - | solrfacetsearchbackoffice, adaptivesearch | 0 | 41 | N | N | Y | 13
adaptivesearchfacades | - | adaptivesearch | 1 | 4 | N | N | N | 0
adaptivesearchsamplesaddon | - | adaptivesearch, addonsupport | 2 | 6 | N | N | N | 1
adaptivesearchsolr | - | adaptivesearch, solrfacetsearch | 1 | 7 | N | N | N | 5
adaptivesearchwebservices | - | webservicescommons, groovynature, adaptivesearchfacades | 1 | 1 | Y | N | N | 0

### Search: Search Services (CIS)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
backofficesearchservices | - | backoffice, searchservices | 4 | 50 | N | N | Y | 27
searchbackoffice | - | platformbackoffice, searchservices | 1 | 9 | N | N | Y | 11
searchprovidercssearchbackoffice | - | platformbackoffice, searchprovidercssearchservices | 1 | 3 | N | N | Y | 1
searchprovidercssearchservices | - | searchservices, apiregistryservices | 2 | 111 | N | N | N | 71
searchservices | - | - | 21 | 1 | N | N | N | 383

### Search: Solr / Search & Navigation

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
backofficesolrsearch | - | solrfacetsearchbackoffice | 5 | 86 | N | N | Y | 49
solrfacetsearch | - | - | 40 | 199 | N | N | N | 149
solrfacetsearchbackoffice | - | solrfacetsearch, platformbackoffice | 2 | 15 | N | N | Y | 1
solrserver | - | - | - | 4 | N | N | N | 0

### Backoffice Framework & Applications

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
backoffice | - | auditreportservices, alluicommons | 14 | 278 | Y | N | N | 545
classificationgroupsservices | - | - | 3 | 19 | N | N | N | 20
mediaconversionbackoffice | - | cms, platformbackoffice, mediaconversion | 2 | 10 | N | N | Y | 2
patchesbackoffice | - | platformbackoffice, backoffice, patches | 1 | 3 | N | N | Y | 0
pcmbackoffice | - | backoffice, classificationgroupsservices | 0 | 45 | N | N | Y | 28
pcmbackofficesamplesaddon | - | addonsupport, pcmbackoffice | - | 9 | N | N | N | 4
platformbackoffice | - | backoffice | 5 | 117 | N | N | Y | 116
samlssobackoffice | - | backoffice, samlsinglesignon | 2 | 6 | N | N | N | 2
y2ysyncbackoffice | - | datahubadapter, y2ysync, platformbackoffice | 2 | 11 | N | N | Y | 1
ybackoffice | - | backoffice | 2 | 8 | N | N | Y | 5

### Subscriptions

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
cissubscription | - | acceleratorservices, subscriptionfacades | - | 53 | N | N | N | 30
subscriptionbackoffice | - | cms, promotionsbackoffice, subscriptionservices | 2 | 9 | N | N | Y | 3
subscriptionbundlebackoffice | - | subscriptionbundleservices, subscriptionbackoffice, configurablebundlebackoffice | 1 | 3 | N | N | Y | 2
subscriptionbundlefacades | - | subscriptionbundleservices, subscriptionfacades, configurablebundlefacades | 2 | 4 | N | N | N | 5
subscriptionbundleservices | - | subscriptionservices, configurablebundleservices | 0 | 11 | N | N | N | 22
subscriptionfacades | - | commercefacades, subscriptionservices | - | 80 | N | N | N | 45
subscriptionocc | - | commercewebservices, subscriptionfacades | - | 1 | N | N | N | 8
subscriptionocctests | - | commercewebservicestests, subscriptionocc | 2 | 2 | N | N | N | 3
subscriptionservices | - | commerceservices | 25 | 82 | N | N | N | 112

### Configurator / Complex Products (SAP CPQ / Variant Config)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
sapproductconfigb2baddon | - | sapproductconfigb2bservices, sapproductconfigfacades, b2bacceleratorfacades, acceleratorstorefrontcommons, addonsupport | 2 | 4 | N | Y | N | 6
sapproductconfigb2bservices | - | cms, b2bacceleratorservices, sapproductconfigservices | 2 | 2 | N | N | N | 4
sapproductconfigfacades | - | sapproductconfigservices, commercefacades | 2 | 75 | N | N | N | 162
sapproductconfigocc | - | commercewebservices, sapproductconfigfacades, commercefacades | 1 | 2 | N | N | N | 38
sapproductconfigocctests | - | sapproductconfigocc, sapproductconfigservices, commercewebservicestests | 1 | 2 | N | N | N | 4
sapproductconfigrules | - | cms, sapproductconfigservices, ruledefinitions, droolsruleengineservices, commerceservices | 3 | 50 | N | N | N | 92
sapproductconfigrulesbackoffice | - | rulebuilderbackoffice, commerceservicesbackoffice, sapproductconfigrules, sapproductconfigservices | 2 | 11 | N | N | Y | 25
sapproductconfigruntimeinterface | - | cms2 | 2 | 9 | N | N | N | 120
sapproductconfigruntimemock | - | sapproductconfigruntimeinterface | 2 | 10 | N | N | N | 46
sapproductconfigservices | - | sapproductconfigruntimemock, commerceservices, webservicescommons | 10 | 101 | N | N | N | 193
ysapproductconfigaddon | - | acceleratorstorefrontcommons, addonsupport, sapproductconfigfacades | 15 | 11 | N | Y | N | 104

### Configurable Bundles & Text-Field Configurator

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
configurablebundleaddon | - | addonsupport, acceleratorstorefrontcommons, configurablebundlefacades | 1 | 4 | N | Y | N | 6
configurablebundlebackoffice | - | configurablebundleservices, pcmbackoffice, validation, backofficesolrsearch | 1 | 39 | N | N | Y | 15
configurablebundlefacades | - | cms, configurablebundleservices, commercefacades | 1 | 26 | N | N | N | 25
configurablebundleocc | - | configurablebundlefacades, commercewebservices | 1 | 4 | N | N | N | 3
configurablebundleocctests | - | configurablebundleocc, commercewebservicestests | 1 | 2 | N | N | N | 4
configurablebundleservices | - | cms2, commerceservices | 14 | 54 | N | N | N | 132
textfieldconfiguratortemplateaddon | - | addonsupport, textfieldconfiguratortemplatefacades, acceleratorstorefrontcommons | 2 | 4 | N | Y | N | 12
textfieldconfiguratortemplatebackoffice | - | cms, backoffice, textfieldconfiguratortemplateservices | 1 | 3 | N | N | N | 4
textfieldconfiguratortemplatefacades | - | cms, textfieldconfiguratortemplateservices, commerceservices, commercefacades | 2 | 7 | N | N | N | 8
textfieldconfiguratortemplateocc | - | commercewebservices, commercewebservicescommons, textfieldconfiguratortemplatefacades | - | 1 | N | N | N | 3
textfieldconfiguratortemplateoccaddon | - | addonsupport, commercewebservicescommons, commercefacades, textfieldconfiguratortemplatefacades | 1 | 4 | N | Y | N | 6
textfieldconfiguratortemplateocctest | - | textfieldconfiguratortemplateoccaddon, ycommercewebservicestest | 1 | 2 | N | N | N | 4
textfieldconfiguratortemplateocctests | - | textfieldconfiguratortemplateocc, commercewebservicestests, commerceservices | - | 2 | N | N | N | 7
textfieldconfiguratortemplateservices | - | commerceservices, cms | 3 | 5 | N | N | N | 7

### Marketplace

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
marketplaceaddon | - | addonsupport, marketplacefacades, consignmenttrackingfacades, acceleratorstorefrontcommons | 3 | 5 | N | Y | N | 19
marketplacebackoffice | - | backoffice, marketplaceservices | 1 | 18 | N | N | Y | 0
marketplacebackofficesamplesaddon | - | pcmbackofficesamplesaddon | 2 | 4 | N | N | N | 2
marketplacefacades | - | acceleratorfacades, marketplaceservices | 1 | 30 | N | N | N | 27
marketplaceocc | - | commercewebservicescommons, acceleratorfacades, marketplacefacades | 1 | 1 | N | N | N | 9
marketplaceoccaddon | - | addonsupport, commercewebservicescommons, acceleratorfacades, marketplacefacades | 1 | 5 | N | Y | N | 10
marketplacepromotionenginesamplesaddon | - | addonsupport | 2 | 4 | N | N | N | 2
marketplaceservices | - | acceleratorcms, consignmenttrackingservices, ruledefinitions, droolsruleengineservices | 9 | 72 | N | N | N | 132
marketplacestore | - | commerceservices, marketplaceservices | 2 | 20 | N | N | N | 5
yacceleratormarketplaceintegration | - | marketplaceservices | - | 58 | N | N | N | 2

### China Accelerator (Localization Suite)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
chineseaddressaddon | - | addonsupport, acceleratorstorefrontcommons, chineseaddressfacades | 3 | 5 | N | Y | N | 17
chineseaddressbackoffice | - | cms, backoffice, chineseaddressservices | 2 | 7 | N | N | Y | 1
chineseaddressfacades | - | chineseaddressservices, commercefacades | 2 | 10 | N | N | N | 14
chineseaddressocc | - | chinesecommercewebservicescommons, chineseaddressfacades | 1 | 1 | N | N | N | 5
chineseaddressoccaddon | - | addonsupport, chinesecommercewebservicescommons, chineseaddressfacades | 1 | 4 | N | Y | N | 5
chineseaddressocctests | - | commercewebservicestests, chineseaddressocc | 2 | 1 | N | N | N | 4
chineseaddressservices | - | acceleratorservices | 4 | 10 | N | N | N | 27
chinesecommerceorgaddressaddon | - | addonsupport, chineseaddressfacades, chinesecommerceorgaddressfacades, acceleratorstorefrontcommons | 1 | 4 | N | Y | N | 11
chinesecommerceorgaddressfacades | - | b2bcommercefacades, chineseaddressservices | 1 | 2 | N | N | N | 3
chinesecommercewebservicescommons | - | commercewebservicescommons | 1 | 1 | N | N | N | 1
chineselogisticaddon | - | addonsupport, chineselogisticfacades, acceleratorstorefrontcommons | 0 | 4 | N | Y | N | 8
chineselogisticbackoffice | - | cms, backoffice, chineselogisticservices | 2 | 9 | N | N | Y | 0
chineselogisticfacades | - | chineselogisticservices, acceleratorfacades | 1 | 9 | N | N | N | 11
chineselogisticocc | - | chinesecommercewebservicescommons, chineselogisticfacades | 1 | 1 | N | N | N | 5
chineselogisticoccaddon | - | addonsupport, chinesecommercewebservicescommons, chineselogisticfacades | 1 | 4 | N | Y | N | 5
chineselogisticocctests | - | commercewebservicestests, chineselogisticocc | 2 | 1 | N | N | N | 3
chineselogisticservices | - | chineseaddressservices | 4 | 9 | N | N | N | 22
chinesepaymentaddon | - | addonsupport, chinesepaymentfacades, acceleratorstorefrontcommons | 5 | 4 | N | Y | N | 17
chinesepaymentfacades | - | chinesepaymentservices, acceleratorfacades | 1 | 14 | N | N | N | 18
chinesepaymentmock | - | chinesepaymentfacades | 1 | 3 | N | N | N | 3
chinesepaymentocc | - | chinesepaymentfacades, chinesecommercewebservicescommons | 1 | 1 | N | N | N | 8
chinesepaymentoccaddon | - | addonsupport, chinesepaymentfacades, chinesecommercewebservicescommons | 1 | 4 | N | Y | N | 8
chinesepaymentocctests | - | commercewebservicestests, chinesepaymentocc, chinesepspalipayservices, chinesepaymentmock | 2 | 1 | N | N | N | 3
chinesepaymentservices | - | cms, payment, commercefacades, commerceservices | 4 | 12 | N | N | N | 24
chineseproductsharingaddon | - | addonsupport, acceleratorstorefrontcommons | 2 | 4 | N | Y | N | 6
chineseprofileaddon | - | addonsupport, acceleratorstorefrontcommons, chineseprofilefacades | 3 | 5 | N | Y | N | 14
chineseprofilefacades | - | chineseprofileservices, chinesepaymentfacades, chineseaddressfacades, stocknotificationfacades, customercouponfacades | 2 | 26 | N | N | N | 31
chineseprofileocc | - | chinesecommercewebservicescommons, chineseprofilefacades | 1 | 2 | N | N | N | 10
chineseprofileoccaddon | - | addonsupport, chinesecommercewebservicescommons, chineseprofilefacades | 1 | 5 | N | Y | N | 10
chineseprofileocctests | - | commercewebservicestests, chineseprofileocc | 2 | 1 | N | N | N | 3
chineseprofileservices | - | chineseaddressservices, notificationservices | 4 | 14 | N | N | N | 31
chinesepspalipaysamplesaddon | - | addonsupport | 1 | 4 | N | N | N | 2
chinesepspalipaysbackoffice | - | platformbackoffice, chinesepspalipayservices | 2 | 7 | N | N | Y | 1
chinesepspalipayservices | - | chinesepaymentservices, acceleratorservices | 3 | 16 | N | N | N | 40
chinesepspwechatpaymentaddon | - | addonsupport, chinesepaymentfacades, chinesepspwechatpayservices, acceleratorstorefrontcommons | 2 | 4 | N | Y | N | 7
chinesepspwechatpaysamplesaddon | - | addonsupport | 1 | 4 | N | N | N | 2
chinesepspwechatpaysbackoffice | - | cms, backoffice, chinesepspwechatpayservices | 1 | 3 | N | N | Y | 1
chinesepspwechatpayservices | - | chinesepaymentservices, acceleratorservices | 3 | 13 | N | N | N | 45
chinesestoreaddon | - | addonsupport, acceleratorstorefrontcommons, chinesestoreservices | 2 | 4 | N | Y | N | 5
chinesestoreservices | - | basecommerce | 1 | 4 | N | N | N | 9
chinesetaxinvoiceaddon | - | addonsupport, acceleratorstorefrontcommons, chinesetaxinvoicefacades | 0 | 4 | N | Y | N | 10
chinesetaxinvoicebackoffice | - | cms, backoffice, chinesetaxinvoiceservices | 2 | 9 | N | N | Y | 0
chinesetaxinvoicefacades | - | chinesetaxinvoiceservices, acceleratorfacades | 1 | 5 | N | N | N | 11
chinesetaxinvoiceocc | - | chinesecommercewebservicescommons, chinesetaxinvoicefacades | 1 | 1 | N | N | N | 5
chinesetaxinvoiceoccaddon | - | addonsupport, chinesecommercewebservicescommons, chinesetaxinvoicefacades | 1 | 4 | N | Y | N | 5
chinesetaxinvoiceocctests | - | commercewebservicestests, chinesetaxinvoiceocc | 2 | 1 | N | N | N | 3
chinesetaxinvoiceservices | - | - | 3 | 2 | N | N | N | 9
verticalnavigationaddon | - | addonsupport, acceleratorcms | 3 | 4 | N | Y | N | 6

### B2C Accelerator & Addons

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
apparelstore | - | acceleratorservices | 2 | 2 | N | N | N | 4
captchaaddon | - | cms, addonsupport, acceleratorservices | - | 4 | N | Y | N | 11
electronicsstore | - | acceleratorservices | 2 | 2 | N | N | N | 4
hybrisanalyticsaddon | - | addonsupport | 2 | 4 | N | Y | N | 9
multicountrysampledataaddon | - | addonsupport | 1 | 5 | N | N | N | 6
wishlist | - | commerceservices | 3 | 12 | N | N | N | 26
wishlistfacades | - | wishlist, commercefacades | - | 10 | N | N | N | 11

### yforms (Orbeon Dynamic Forms)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
orbeonweb | - | - | - | 5 | Y | N | N | 7
xyformsbackoffice | - | acceleratorservices, xyformsservices, xyformsfacades, backoffice | 1 | 10 | N | N | Y | 20
xyformsfacades | - | xyformsservices, commercefacades | - | 14 | N | N | N | 34
xyformssamples | - | addonsupport, cms2, xyformsstorefrontcommons | 1 | 4 | N | Y | N | 6
xyformsservices | - | acceleratorservices | 7 | 25 | N | N | N | 41
xyformsstorefrontcommons | - | addonsupport, xyformsfacades | 1 | 4 | N | Y | N | 7
xyformsweb | - | xyformsfacades, acceleratorservices, webservicescommons | 1 | 1 | Y | N | N | 12

### Cloud Hotfolder & Misc Infra Modules

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
azurecloudhotfolder | - | cloudcommons, cloudhotfolder, azurecloud, springintegrationlibs | 1 | 46 | N | N | N | 28
cloudcommons | - | springintegrationlibs, commerceservices, webservicescommons | 6 | 10 | N | N | N | 109
cloudhotfolder | - | acceleratorservices, commerceservices, cloudcommons | 0 | 8 | N | N | N | 40
npmancillary | - | - | - | - | N | N | N | 5

### DTNA Custom -- Daimler Core Modules (bin/custom/daimler)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
daimlerbackoffice | - | acceleratorbackoffice, daimlercore, daimlerfacades, customersupportbackoffice, daimlerintegration, productlistservices, backofficesolrsea... | 1 | 146 | N | N | Y | 124
daimlercore | - | acceleratorcms, solrserver, b2bcommerce, b2bacceleratorservices, b2bapprovalprocess, esdbmessagesservices, mediaconversion, ruleengineser... | 341 | 1320 | N | N | N | 2923
daimlerfacades | - | groovynature, acceleratorfacades, b2bcommercefacades, daimlercore, facadecache, daimlerassistedservicefacades, cmsfacades, b2bapprovalpro... | - | 844 | N | N | N | 872
daimlerfulfilmentprocess | - | acceleratorservices, ticketsystem, daimlerintegration, basecommerce, b2bcommerce | 2 | 46 | N | N | N | 188
daimlerinitialdata | - | mediaconversion, daimlercore, productlistservices, commerceservices, cxtranslations | - | 6 | N | N | N | 21
daimlerintegration | - | acceleratorservices, daimlerfacades, resilience4y, commercewebservicescommons, couponservices, azurecloudhotfolder, commercedbsync | 1 | 451 | Y | N | N | 1879
daimlerinterfacemocks | - | webservicescommons, resilience4y, daimlerintegration, esdbmessagesservices, dtpayservices | 2 | 8 | Y | N | N | 57
daimlerocc | - | commercewebservices, daimlercore, daimlerfacades, b2bocc, cmsocc, cxtranslations | 2 | 8 | N | N | N | 67
daimlerstorefront | - | daimlerpunchoutaddon, daimlerb2baccaddon, assistedservicestorefront, smarteditaddon, acceleratorstorefrontcommons, daimlerfacades, produc... | - | - | Y | N | N | 703
daimlertest | - | daimlerfacades, electronicsstore, apparelstore | - | 3 | N | N | N | 3
facadecachehac | - | facadecache | 1 | 3 | N | N | N | 5

### DTNA Custom -- Multicountry (bin/custom/multicountry)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
contextualattributevalues | - | solrfacetsearch, multicountry | 5 | 21 | N | N | N | 27
contextualattributevaluesbackoffice | - | backoffice, solrfacetsearch, backofficesolrsearch, contextualattributevalues, multicountrywidgetsbackoffice | 1 | 18 | N | N | Y | 31
multicountry | - | basecommerce, cms2, acceleratorservices, commercefacades, adaptivesearch, promotionengineservices, ruleengineservices | 8 | 67 | N | N | N | 76
multicountrybackoffice | - | pcmbackoffice, backofficesolrsearch, npmancillary, multicountry | - | - | N | N | Y | 7
multicountryocc | - | commercewebservices, multicountry, contextualattributevalues | - | - | N | N | N | 4
multicountrywidgetsbackoffice | - | pcmbackoffice, backofficesolrsearch, adaptivesearchbackoffice, adaptivesearchsolr, multicountry | 1 | 29 | N | N | Y | 29

### DTNA Custom -- ISV Payment, OPF Adapter & Fulfilment (bin/custom)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
dtpayservices | - | isvpayment, resilience4y, daimlercore | 9 | 22 | N | N | N | 111
isvb2bpaymentaddon | - | addonsupport, b2bacceleratoraddon, isvpaymentaddon, isvfulfilmentprocess, commerceservices | 3 | 17 | N | Y | N | 24
isvb2cpaymentaddon | - | addonsupport, isvpaymentaddon | 1 | 4 | N | Y | N | 8
isvfulfilmentprocess | - | acceleratorservices, ticketsystem, isvpayment | 2 | 30 | N | N | N | 139
isvpayment | - | daimlercore, commerceservices, b2bcommerce, resilience4y | 18 | 110 | N | N | N | 264
isvpaymentaddon | - | acceleratorstorefrontcommons, isvpayment, addonsupport | 2 | 41 | N | Y | N | 76
isvpaymentsampledata | - | commerceservices | 1 | 2 | N | N | N | 9

### DTNA Custom -- Resilience & DB Sync (bin/custom/resilience4y, bin/custom/commerce-db-sync)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
commercedbsync | - | azurecloud | 5 | 61 | N | N | N | 173
commercedbsynchac | - | commercedbsync | 2 | 12 | N | N | N | 17
commercedbsynctest | - | commercedbsync | 2 | 1 | N | N | N | 39
resilience4y | - | cms | 2 | 9 | N | N | N | 29
resilience4yhac | - | resilience4y | 2 | 2 | N | N | N | 6

### DTNA Custom -- Messaging, Facade Cache, Translations & Misc (bin/custom)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
cxaocc | - | addonsupport, commercewebservicescommons | 2 | 8 | N | Y | N | 11
cxtranslations | - | cms2, commercewebservices, outboundservices | 21 | 44 | N | N | N | 113
cxtranslationsbackoffice | - | backoffice, acceleratorbackoffice, platformbackoffice, cxtranslations | 3 | 26 | N | N | Y | 40
esdbmessagesbackoffice | - | backoffice, esdbmessagesservices | - | 2 | N | N | N | 4
esdbmessagesservices | - | acceleratorservices, addonsupport | 3 | 7 | N | N | N | 20
facadecache | - | - | 2 | 20 | N | N | N | 21
productlistservices | - | commercefacades, daimlercore, daimlerassistedservicefacades | 7 | 25 | N | N | N | 54

### DTNA Custom -- B2B Addon, Punchout Addon, Assisted-Service Facade & Patches (bin/custom)

Extension | Description | Depends On | #ItemTypes | #SpringBeans | Web? | Storefront-addon? | Backoffice? | ~JavaFiles
---|---|---|---|---|---|---|---|---
daimlerassistedservicefacades | - | assistedservicefacades, daimlercore, esdbmessagesservices | - | 30 | N | N | N | 26
daimlerb2baccaddon | - | b2bacceleratorfacades, acceleratorstorefrontcommons, addonsupport, daimlerfacades | - | 43 | N | Y | N | 64
daimlerpatches | - | daimlerinitialdata, daimlercore, adaptivesearch, patches, cxtranslations | - | 37 | N | N | N | 104
daimlerpunchoutaddon | - | addonsupport, b2bpunchout, acceleratorstorefrontcommons, daimlercore, daimlerassistedservicefacades | 0 | 2 | N | Y | N | 32

## 3. Coverage vs. the five deep-dive agents

Mapped against the five domain deep-dive agents running in parallel:

**Covered (at least partially) by another agent's deep dive:**
- *Rule Engine & Promotion Engine*, *Timed-Access Promotion Engine*, *Coupons (General & Customer)*, *Personalization Promotions*, and the promotions/voucher rows inside *Base Commerce* → rule-engine/promotion/voucher agent.
- *Catalog, europe1, core* rows inside *Core Platform (SAP OOTB Foundation)*, plus the product/pricing-relevant rows of *Commerce Services & OCC Web Services* → catalog agent.
- The order-parts rows of *Commerce Services & OCC Web Services*, all of *Core Accelerator & Storefront Framework*, `daimlerfacades`/`daimlerocc` in *DTNA Custom — Daimler Core*, `daimlerb2baccaddon` in *DTNA Custom — B2B/Punchout/Assisted/Patches*, *DTNA Custom — Multicountry*, and *Order Management & Warehousing* (fulfilment-process side) → customer/cart/checkout/order agent.
- *DTNA Custom — ISV Payment, OPF Adapter & Fulfilment*, *B2B Punchout*, *Integration APIs*, *Event Tracking/Message Center/API Registry/SAP BTP*, *DTNA Custom — Resilience & DB Sync*, and *DTNA Custom — Messaging, Facade Cache, Translations & Misc* → payment/integration/fulfilment agent.
- `daimlerbackoffice` in *DTNA Custom — Daimler Core*, `cxtranslations`/`cxtranslationsbackoffice` in *DTNA Custom — Messaging/Cache/Translations*, *Assisted Services*, *CMS / Web Content Management System*, and the Solr rows of *Search: Solr / Search & Navigation* / *Search: Adaptive Search* → CMS/backoffice/search/translation agent.

**NOT covered by any of the five agents — exist only in this structural inventory:**

- **Subscriptions** (`modules/subscriptions`, `modules/subscription-bundles` — 9 extensions: `cissubscription`, `subscriptionservices`, `subscriptionfacades`, `subscriptionbackoffice`, `subscriptionocc(tests)`, plus the bundle variants). Implements recurring-order/subscription commerce (CIS — Commerce Item Subscription) layered on top of `commerceservices`, with its own OCC endpoints, facades, and Backoffice cockpit; `subscriptionbundleservices` further composes subscriptions with `configurablebundleservices`.

- **Configurator / Complex Products** (`modules/configurator-complex-products` — 11 extensions; plus the closely related **Configurable Bundles & Text-Field Configurator** group — 14 extensions) and its rule dependency on `droolsruleengineservices`/`ruledefinitions`. This is SAP's Variant Configuration / CPQ integration (`sapproductconfig*`) for complex/configurable products, with B2B and B2C storefront addons, OCC endpoints, and a Backoffice rule-authoring UI (`sapproductconfigrulesbackoffice`). `configurablebundle*` and `textfieldconfiguratortemplate*` are siblings that let merchants sell fixed/templated product bundles without full variant configuration.

- **Data Hub Adapter** (`modules/data-hub-adapter` — 4 extensions: `datahubclient`, `datahubadapter`, `datahubbackoffice`, `dataimportcommons`). The legacy SAP Data Hub integration/import pipeline for bulk master-data loading into Commerce, distinct from the newer `integration-apis` (inbound/outbound/OData/webhook) stack that the payment/integration agent already covers.

- **Marketplace** (`modules/marketplace` — 10 extensions). A multi-vendor marketplace layer (`marketplaceservices`, `marketplacefacades`, `marketplaceocc`, `marketplaceaddon`, `marketplacestore`, plus sample-data/promotion addons) built on `consignmenttrackingservices` and `ruledefinitions`, letting third-party sellers list and fulfill orders within the same storefront.

- **China Accelerator (Localization Suite)** (`modules/china-accelerator-*` — 48 extensions across address, addons, Alipay PSP, logistics, payment, people-profile, tax-invoice, and WeChat PSP sub-themes). A full China-market localization bundle (address formats, Alipay/WeChat payment service providers, tax-invoice compliance, China-specific logistics and customer profile handling) layered on the base accelerator — present in the codebase but with no obvious DTNA/Daimler usage signal and not mentioned by name in any of the five agent briefs.

- **B2C Accelerator & Addons** (`modules/b2c-accelerator`, `modules/b2c-accelerator-addons` — 7 extensions: `apparelstore`, `electronicsstore` reference storefronts, `captchaaddon`, `hybrisanalyticsaddon`, `wishlist`/`wishlistfacades`, `multicountrysampledataaddon`). Reference B2C sample stores and generic storefront addons (captcha, analytics, wishlist) not explicitly named in any agent's scope.

- **yforms (Orbeon Dynamic Forms)** (`modules/yforms` — 7 extensions). SAP's Orbeon-based dynamic-form engine (`orbeonweb`, `xyforms*`) for building custom web forms inside Commerce; no signal any of the five agents claim it.

- **Cloud Hotfolder & Misc Infra** (`modules/cloudhotfolder`, `modules/cloudcommons`, `modules/azurecloudhotfolder`, `modules/npm-ancillary` — 4 extensions). Generic Azure-based hot-folder import/export plumbing and an NPM-artifact helper; `azurecloudhotfolder` is a dependency of `daimlerintegration` but the module itself isn't named in any agent brief.

- **Backoffice Framework & Applications** (`modules/backoffice-framework`, `modules/backoffice-applications`, `modules/backoffice-addons` — 10 extensions: `backoffice`, `platformbackoffice`, `ybackoffice`, `pcmbackoffice`, `samlssobackoffice`, `y2ysyncbackoffice`, etc.) — the generic Backoffice cockpit *framework* itself (as opposed to `daimlerbackoffice`/`cxtranslationsbackoffice` which the CMS agent covers) is only implicitly touched by the CMS agent's backoffice focus; flagging it here since it wasn't named explicitly.

- **Core Platform Modules — Cloud/Patches/SSO/Embedded Server** (`bin/modules/platform` — 21 extensions: `azurecloud`, `azuredtu`, `bdcintegration`, `deltadetection`, `y2ysync`, `patches`, `patchesdemo`, `samlsinglesignon`, `mediaconversion`, `embeddedserver`, `tomcatembeddedserver`, `ydocumentcart`, etc.). Low-level SAP platform infrastructure (Azure cloud plumbing, patch mechanism, SAML SSO, embedded Tomcat, delta-detection sync) that underlies almost everything else but isn't itself a named business domain in any of the five briefs.

- **Web Services Commons, Event Tracking, and API Registry / SAP BTP-Kyma Integration** — generic cross-cutting infra (`webservicescommons`, `swaggerintegration`, `eventtracking*`, `apiregistry*`, `kymaintegration*`) that underpins the payment/integration agent's named extensions but isn't itself enumerated by name.

## 4. Total confirmed

**447 extensions** confirmed present and placed in tables (script cross-check: `TOTAL EXTENSIONS: 447`, `TOTAL PLACED IN TABLES: 447`, `UNCLAIMED COUNT: 0`).
