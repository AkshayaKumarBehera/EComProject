-- ============================================================================
-- catalog-items-ddl.sql
--
-- Best-effort, portable (PostgreSQL-leaning) SQL DDL translation of
-- bin/platform/ext/catalog/resources/catalog-items.xml (SAP Commerce / hybris
-- item-type definition file), plus every "Product" itemtype redeclaration
-- found across the codebase (core-items.xml, catalog-items.xml x2,
-- europe1-items.xml, basecommerce-items.xml, customerreview-items.xml,
-- commerceservices-items.xml, acceleratorservices-items.xml), merged into a
-- single Products table - see SECTION 2 below for full provenance.
--
-- Simplifying assumptions:
--  1. localized:X attributes are NOT columns on the main table; each item
--     type that has at least one localized attribute gets a companion
--     "<Table>Lp" table (item_pk, lang_pk, one column per localized attr).
--  2. Attributes with <persistence type="dynamic"/> or type="jalo" are
--     computed/handler-backed and are NOT persisted as columns; they are
--     recorded only as inline comments.
--  3. Attributes with persistence type="cmp" (component-mapped, e.g.
--     VariantType.superType / VariantAttributeDescriptor.enclosingType) are
--     treated the same as dynamic/jalo and skipped, since they are not
--     plain "property" columns either.
--  4. Any attribute whose type is a collection/list/set type (local
--     <collectiontype> or an external one such as MediaCollection,
--     StringCollection, ItemCollection, LanguageCollection, ...) is skipped
--     as a column, regardless of its declared persistence, since a
--     collection cannot be represented as a single scalar/FK column in this
--     simplified model. In real hybris these are backed by generic n:m
--     link tables or generic collection storage.
--  5. <maptypes> are skipped entirely - hybris persists all maps via a
--     single generic runtime mechanism, not per-maptype tables. Attributes
--     typed with a maptype are skipped as columns (see list below).
--  6. Item-type references (attribute type="SomeItemType") become BIGINT FK
--     columns named p_<qualifier>_pk. If SomeItemType is not itself
--     generated in this file (core-platform type such as Currency,
--     Language, User, Country, Principal, Media, Unit, ComposedType,
--     AttributeDescriptor, Item, AbstractOrderEntry, ImpexMedia,
--     ProductPriceGroup, ProductTaxGroup, ProductDiscountGroup, ...), the
--     FK still points at a plausibly-named table assumed to exist
--     elsewhere - flagged with "-- external/core-platform type, table
--     assumed to exist elsewhere". NOTE: "Product" itself is NOT in this
--     external list - it now has a real local `Products` table, see
--     SECTION 2 (its own definition also lives in a generate="false"
--     itemtype, but unlike the others it was intentionally reconstructed
--     from its master definition in core-items.xml plus every redeclaration
--     that adds attributes to it).
--  7. Enum references become VARCHAR(100) FK columns named p_<qualifier>
--     referencing the enum's lookup table `code` column.
--  8. Relations WITHOUT an explicit <deployment> and with a one:many shape
--     are folded into a FK column p_<sourceQualifier>_pk on the "many"
--     side's table (no separate link table). Relations WITH an explicit
--     <deployment>, or with a many:many shape, get their own link table
--     (source_pk, target_pk, optional position column when ordered).
--  9. To sidestep table-creation ordering problems, every CREATE TABLE
--     defines only its own columns (PK + typed columns, no inline
--     REFERENCES). All foreign-key relationships (attribute-based item
--     refs, enum refs, relation-derived columns, link-table columns, and
--     Lp-table item_pk columns) are added in one final
--     "FOREIGN KEYS" section via ALTER TABLE ... ADD CONSTRAINT.
-- 10. Every generated table gets a synthetic `pk BIGINT PRIMARY KEY`
--     (hybris's real PK generation mechanism is out of scope here).
-- 11. Itemtypes with generate="false" (Item, ComposedType, Address, Media,
--     Formatter, Document, MediaContainer, LogFile, Customer,
--     AttributeDescriptor, User, ImpExMedia, all ViewType itemtypes, etc.)
--     produce NO table - they are core-platform/base types defined
--     elsewhere, or hybris "view" pseudo-types backed by a SQL SELECT
--     rather than a physical table. EXCEPTION: "Product" is also declared
--     generate="false" everywhere it's redeclared, but its true master
--     definition (core-items.xml:3500) is generate="true" with an explicit
--     deployment table="Products" - so it gets a real table here, merged
--     from all its redeclarations (see SECTION 2).
-- 12. java.math.BigDecimal and java.lang.Object were not covered by the
--     given type-mapping rules; BigDecimal is mapped like Double/Float to
--     DECIMAL(19,4); java.lang.Object is mapped to TEXT, except where an
--     explicit BLOB/java.io.Serializable columntype hint is present, in
--     which case it is mapped to BYTEA. Both are flagged as judgment calls.
-- ============================================================================


-- ============================================================================
-- SECTION 1: ENUM TABLES
-- ============================================================================

CREATE TABLE ClassificationAttributeTypeEnum (code VARCHAR(100) PRIMARY KEY);
-- codes: string, number, boolean, enum, date, reference

CREATE TABLE ClassificationAttributeVisibilityEnum (code VARCHAR(100) PRIMARY KEY);
-- codes: visible, not_visible, visible_in_base, visible_in_variant

CREATE TABLE IDType (code VARCHAR(100) PRIMARY KEY);
-- codes: duns, iln, supplier_specific, buyer_specific, unspecified

CREATE TABLE ArticleStatus (code VARCHAR(100) PRIMARY KEY);
-- codes: bargain, new_article, old_article, new, used, refurbished, core_article, others

CREATE TABLE LineOfBusiness (code VARCHAR(100) PRIMARY KEY);
-- codes: trade, bank, industry, building, government, service

CREATE TABLE ArticleApprovalStatus (code VARCHAR(100) PRIMARY KEY);
-- codes: check, approved, unapproved

CREATE TABLE CategoryDifferenceMode (code VARCHAR(100) PRIMARY KEY);
-- codes: category_new, category_removed

CREATE TABLE ProductDifferenceMode (code VARCHAR(100) PRIMARY KEY);
-- codes: product_new, product_removed, product_pricedifference

CREATE TABLE EclassVersion (code VARCHAR(100) PRIMARY KEY);
-- codes: VERSION_4_10, VERSION_5_00, VERSION_5_10

CREATE TABLE EtimVersion (code VARCHAR(100) PRIMARY KEY);
-- codes: VERSION_2_0, VERSION_3_0

CREATE TABLE ProfiClassVersion (code VARCHAR(100) PRIMARY KEY);
-- codes: VERSION_3_0

CREATE TABLE ProductReferenceTypeEnum (code VARCHAR(100) PRIMARY KEY);
-- codes: ACCESSORIES, BASE_PRODUCT, CONSISTS_OF, DIFF_ORDERUNIT, FOLLOWUP, MANDATORY, SIMILAR, SELECT, SPAREPART, OTHERS, UPSELLING, CROSSELLING

CREATE TABLE ProductInfoStatus (code VARCHAR(100) PRIMARY KEY);
-- dynamic="true"; codes: NONE, SUCCESS, INFO, WARNING, ERROR

CREATE TABLE ConfiguratorType (code VARCHAR(100) PRIMARY KEY);
-- dynamic="true"; no fixed <value> codes declared in the source XML

CREATE TABLE SyncItemStatus (code VARCHAR(100) PRIMARY KEY);
-- codes: IN_SYNC, NOT_SYNC, COUNTERPART_MISSING, ITEM_MISSING, NOT_APPLICABLE, IN_PROGRESS, SYNC_RULES_VIOLATED

-- NOTE: <maptypes> are skipped per assumption #5 - hybris persists all maps
-- generically at runtime, not via per-maptype tables. Maptype codes seen in
-- this file: ArticleStatusMapType, localized:ArticleStatusMapType,
-- IDTypeMapType, String2StringMapType, SelectedAttributeDescriptorMapType,
-- AttributeValuesMap.


-- ============================================================================
-- SECTION 2: PRODUCT TABLE (merged across extensions)
--
-- "Product" (generate="false" in catalog-items.xml itself) is a core-platform
-- type whose real definition lives in core-items.xml, then gets attributes
-- bolted on by *redeclaring* the itemtype (same code="Product", generate=
-- "false") in several other extensions. Each redeclaration only adds
-- attributes/indexes to the one physical "Products" table - it does not
-- create a separate table. Redeclarations merged here, in the order hybris
-- would apply them:
--   1. core-items.xml:3500            (jaloclass, deployment table="Products"
--                                       typecode="1" propertytable="ProductProps";
--                                       generate="true" - this is the master def)
--   2. catalog-items.xml:1286         (catalog-awareness: catalog, catalogVersion,
--                                       online/offlineDate, ean, approvalStatus, ...)
--   3. catalog-items.xml:2208         (variantType, for the variants subsystem)
--   4. europe1-items.xml:445          (Europe1PriceFactory_PPG/PTG/PDG groups,
--                                       europe1Prices/Taxes/Discounts)
--   5. basecommerce-items.xml:1441    (barcodes - jalo, not persisted)
--   6. customerreview-items.xml:108   (numberOfReviews/averageRating - jalo,
--                                       computed, not persisted)
--   7. commerceservices-items.xml:418 (summary, galleryImages, reviewCount,
--                                       reviewRating)
--   8. acceleratorservices-items.xml:388 (sequenceId)
--
-- This introduces two new external/core-platform FK targets not seen
-- elsewhere in this file: Unit (core-items.xml, generate="false" here) and
-- ProductPriceGroup/ProductTaxGroup/ProductDiscountGroup (europe1-items.xml
-- price/tax/discount group types, not modeled in this DDL).
-- ============================================================================

CREATE TABLE Products (
    pk                             BIGINT PRIMARY KEY,

    -- (1) core-items.xml:3500 - master definition
    p_code                          VARCHAR(255) NOT NULL,
    -- name: localized:java.lang.String, see ProductsLp
    p_unit_pk                       BIGINT,   -- external/core-platform type (Unit), table assumed to exist elsewhere
    -- description: localized:java.lang.String (HYBRIS.LONG_STRING/CLOB), see ProductsLp
    p_thumbnail_pk                  BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_picture_pk                    BIGINT,   -- external/core-platform type, table assumed to exist elsewhere

    -- (2) catalog-items.xml:1286 - catalog-awareness
    p_catalog_pk                    BIGINT NOT NULL,
    p_catalogversion_pk             BIGINT NOT NULL,
    p_onlinedate                    TIMESTAMP,
    p_offlinedate                   TIMESTAMP,
    p_ean                           VARCHAR(255),
    p_supplieralternativeaid        VARCHAR(255),
    -- buyerIDS: IDTypeMapType, maptype - not persisted per assumption #5
    p_manufactureraid               VARCHAR(255),
    p_manufacturername              VARCHAR(255),
    -- manufacturerTypeDescription: localized:java.lang.String, see ProductsLp
    p_erpgroupbuyer                 VARCHAR(255),
    p_erpgroupsupplier              VARCHAR(255),
    p_deliverytime                  DECIMAL(19,4),
    -- specialTreatmentClasses: String2StringMapType, maptype - not persisted per assumption #5
    -- remarks: localized:java.lang.String, see ProductsLp
    -- segment: localized:java.lang.String, see ProductsLp
    p_order                         INTEGER,
    -- articleStatus: localized:ArticleStatusMapType, localized maptype - not persisted per assumption #5
    p_approvalstatus                VARCHAR(100) NOT NULL, -- FK -> ArticleApprovalStatus(code)
    p_contentunit_pk                BIGINT,   -- external/core-platform type (Unit), table assumed to exist elsewhere
    p_numbercontentunits            DECIMAL(19,4),
    p_minorderquantity              INTEGER,
    p_maxorderquantity              INTEGER,
    p_orderquantityinterval         INTEGER,
    p_pricequantity                 DECIMAL(19,4) DEFAULT 1,
    -- normal/thumbnails/detail/logo/data_sheet/others: MediaCollection, collection type - not persisted per assumption #4
    -- untypedFeatures: ProductFeatureCollection, persistence=dynamic - not persisted
    -- classificationIndexString: localized:java.lang.String, persistence=jalo - not persisted
    -- classificationClasses: ClassificationClassList, persistence=dynamic - not persisted
    p_startlinenumber               INTEGER,
    p_endlinenumber                 INTEGER,
    p_xmlcontent                    VARCHAR(255),

    -- (3) catalog-items.xml:2208 - variants subsystem
    p_varianttype_pk                BIGINT,   -- FK -> VariantType(pk), defined locally in this file

    -- (4) europe1-items.xml:445 - Europe1 price/tax/discount groups
    p_europe1pricefactory_ppg_pk    BIGINT,   -- external/core-platform type (ProductPriceGroup), table assumed to exist elsewhere
    p_europe1pricefactory_ptg_pk    BIGINT,   -- external/core-platform type (ProductTaxGroup), table assumed to exist elsewhere
    p_europe1pricefactory_pdg_pk    BIGINT,   -- external/core-platform type (ProductDiscountGroup), table assumed to exist elsewhere
    -- europe1Prices/europe1Taxes/europe1Discounts: dynamic collections, partof - not persisted per assumption #2/#4

    -- (5) basecommerce-items.xml:1441
    -- barcodes: BarcodeMediaCollection, persistence=jalo collection - not persisted

    -- (6) customerreview-items.xml:108 - computed, not persisted
    -- numberOfReviews: java.lang.Integer, persistence=jalo, write=false - not persisted
    -- averageRating: java.lang.Double, persistence=jalo, write=false - not persisted

    -- (7) commerceservices-items.xml:418
    -- summary: localized:java.lang.String (HYBRIS.LONG_STRING), see ProductsLp
    -- galleryImages: MediaContainerList, collection type - not persisted per assumption #4
    p_reviewcount                   INTEGER DEFAULT 0,
    p_reviewrating                  DECIMAL(19,4),

    -- (8) acceleratorservices-items.xml:388
    p_sequenceid                    BIGINT,

    CONSTRAINT uq_products_p_code UNIQUE (p_code)
);
CREATE UNIQUE INDEX Product_Code ON Products (p_code);
CREATE INDEX catalogIDX_Products ON Products (p_catalog_pk);
CREATE INDEX visibilityIDX_Products ON Products (p_approvalstatus, p_onlinedate, p_offlinedate);
CREATE UNIQUE INDEX codeVersionIDX_Products ON Products (p_code, p_catalogversion_pk);
CREATE INDEX versionIDX_Products ON Products (p_catalogversion_pk);

CREATE TABLE ProductsLp (
    item_pk                        BIGINT NOT NULL,
    lang_pk                        BIGINT NOT NULL, -- FK to Language, external type
    p_name                         VARCHAR(255),
    p_description                  TEXT,
    p_manufacturertypedescription  VARCHAR(255),
    p_remarks                      VARCHAR(255),
    p_segment                      VARCHAR(255),
    p_summary                      TEXT,
    PRIMARY KEY (item_pk, lang_pk)
);

-- ============================================================================
-- SECTION 3: ITEM TYPE TABLES (in source-document order)
-- ============================================================================

-- itemtype Item, ComposedType: generate="false" -> no table (core-platform base types)
-- itemtype code="Address": generate="false" -> no table

-- ----------------------------------------------------------------------------
-- itemtype Catalog  (typecode 600)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Catalogs (
    pk                      BIGINT PRIMARY KEY,
    p_id                    VARCHAR(200) NOT NULL,
    -- name: localized:java.lang.String, see CatalogsLp
    p_activecatalogversion_pk BIGINT,
    -- rootCategories: CategoryList, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_defaultcatalog        BOOLEAN NOT NULL,
    -- version: java.lang.String, not persisted as a column (dynamic, attributeHandler="catalogVersionHandler")
    -- mimeRootDirectory: java.lang.String, not persisted as a column (dynamic, attributeHandler="catalogMimeRootDirectoryHandler")
    -- generationDate: java.util.Date, not persisted as a column (dynamic, attributeHandler="catalogGenerationDateHandler")
    -- defaultCurrency: Currency, not persisted as a column (dynamic, attributeHandler="catalogDefaultCurrencyHandler")
    -- inclFreight: java.lang.Boolean, not persisted as a column (dynamic, attributeHandler="catalogIncludeFreightHandler")
    -- inclPacking: java.lang.Boolean, not persisted as a column (dynamic, attributeHandler="catalogIncludePackingHandler")
    -- inclAssurance: java.lang.Boolean, not persisted as a column (dynamic, attributeHandler="catalogIncludeAssuranceHandler")
    -- inclDuty: java.lang.Boolean, not persisted as a column (dynamic, attributeHandler="catalogIncludeDutyHandler")
    -- territories: TerritoryCollection, not persisted as a column (dynamic, attributeHandler="catalogTerritoriesHandler")
    -- languages: LanguageCollection, not persisted as a column (dynamic, attributeHandler="catalogLanguagesHandler")
    -- generatorInfo: java.lang.String, not persisted as a column (dynamic, attributeHandler="catalogGeneratorInfoHandler")
    -- agreements: AgreementCollection, not persisted as a column (dynamic, attributeHandler="catalogAgreementsHandler")
    p_previewurltemplate    VARCHAR(255),
    -- urlPatterns: StringCollection, external collection type with persistence="property"; not persisted as a plain
    --   column in this simplified model (judgment call - see assumption #4); real hybris uses generic collection storage
    -- relation-derived FKs (Catalog is the "many" side of these two 1:n relations):
    p_supplier_pk           BIGINT,   -- Company2ProvidedCatalogs: Company(supplier) 1:n Catalog(providedCatalogs)
    p_buyer_pk              BIGINT,   -- Company2PurchasedCatalogs: Company(buyer) 1:n Catalog(purchasedCatalogs)
    CONSTRAINT uq_catalogs_p_id UNIQUE (p_id)
);
CREATE INDEX idIdx ON Catalogs (p_id);

CREATE TABLE CatalogsLp (
    item_pk     BIGINT NOT NULL,
    lang_pk     BIGINT NOT NULL, -- FK to Language, external type
    p_name      VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype AbstractConfiguratorSetting  (typecode 130)  abstract  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ConfiguratorSettings (
    pk                          BIGINT PRIMARY KEY,
    p_id                        VARCHAR(255) NOT NULL,
    p_catalogversion_pk         BIGINT NOT NULL,
    p_configuratortype          VARCHAR(100) NOT NULL, -- FK -> ConfiguratorType(code)
    p_qualifier                 VARCHAR(255) NOT NULL,
    -- relation-derived (ConfigurationCategory2ConfiguratorSettingsRelation, no explicit <deployment>, one:many)
    p_configurationcategory_pk  BIGINT NOT NULL
);
CREATE INDEX versionIdx ON ConfiguratorSettings (p_catalogversion_pk);
CREATE UNIQUE INDEX idVersionIdx ON ConfiguratorSettings (p_id, p_catalogversion_pk);

-- ----------------------------------------------------------------------------
-- itemtype AbstractOrderEntryProductInfo  (typecode 131)  abstract
-- ----------------------------------------------------------------------------
CREATE TABLE AbstrCfgProductInfo (
    pk                    BIGINT PRIMARY KEY,
    p_productinfostatus   VARCHAR(100) NOT NULL, -- FK -> ProductInfoStatus(code)
    p_configuratortype    VARCHAR(100) NOT NULL, -- FK -> ConfiguratorType(code)
    -- relation-derived (AbstractOrderEntry2AbstractOrderEntryProductInfoRelation, no explicit <deployment>, one:many)
    p_orderentry_pk       BIGINT NOT NULL  -- external/core-platform type, table assumed to exist elsewhere
);

-- ----------------------------------------------------------------------------
-- itemtype Keyword  (typecode 602)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Keywords (
    pk                  BIGINT PRIMARY KEY,
    p_keyword           VARCHAR(255) NOT NULL,
    p_language_pk       BIGINT NOT NULL,  -- external/core-platform type, table assumed to exist elsewhere
    p_catalog_pk        BIGINT NOT NULL,
    p_catalogversion_pk BIGINT NOT NULL,
    CONSTRAINT uq_keywords_p_keyword UNIQUE (p_keyword),
    CONSTRAINT uq_keywords_p_language_pk UNIQUE (p_language_pk),
    CONSTRAINT uq_keywords_p_catalogversion_pk UNIQUE (p_catalogversion_pk)
);
CREATE INDEX keywordIDX ON Keywords (p_keyword);
CREATE INDEX versionIDX_Keywords ON Keywords (p_catalogversion_pk);
CREATE UNIQUE INDEX codeVersionIDX_Keywords ON Keywords (p_keyword, p_catalogversion_pk, p_language_pk);

-- ----------------------------------------------------------------------------
-- itemtype Company  -- extends UserGroup (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Company (
    pk                       BIGINT PRIMARY KEY,
    p_dunsid                 VARCHAR(255),
    p_ilnid                  VARCHAR(255),
    p_buyerspecificid        VARCHAR(255),
    p_id                     VARCHAR(255),
    p_supplierspecificid     VARCHAR(255),
    -- addresses: AddressCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- medias: MediaCollection, external collection type with persistence="property"; not persisted as a plain
    --   column in this simplified model (judgment call - see assumption #4)
    -- shippingAddresses: AddressCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_shippingaddress_pk     BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- unloadingAddresses: AddressCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_unloadingaddress_pk    BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- billingAddresses: AddressCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_billingaddress_pk      BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- contactAddresses: AddressCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_contactaddress_pk      BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_contact_pk             BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_vatid                  VARCHAR(255),
    p_responsiblecompany_pk  BIGINT,
    p_country_pk             BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_lineofbuisness         VARCHAR(100), -- FK -> LineOfBusiness(code)
    p_buyer                  BOOLEAN NOT NULL,
    p_supplier               BOOLEAN NOT NULL,
    p_manufacturer            BOOLEAN NOT NULL,
    p_carrier                BOOLEAN NOT NULL
);

-- ----------------------------------------------------------------------------
-- itemtype Agreement  (typecode 603)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Agreements (
    pk                    BIGINT PRIMARY KEY,
    p_id                  VARCHAR(255) NOT NULL,
    p_startdate           TIMESTAMP,
    p_enddate             TIMESTAMP NOT NULL,
    p_catalog_pk          BIGINT NOT NULL,
    p_buyer_pk            BIGINT,
    p_supplier_pk         BIGINT,
    p_buyercontact_pk     BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_suppliercontact_pk  BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_currency_pk         BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- relation-derived (CatalogVersion2Agreements, no explicit <deployment>, one:many)
    p_catalogversion_pk   BIGINT,
    CONSTRAINT uq_agreements_p_id UNIQUE (p_id)
);

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersion  (typecode 601)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CatalogVersions (
    pk                          BIGINT PRIMARY KEY,
    -- relation-derived (Catalog2VersionsRelation, no explicit <deployment>, one:many, Catalog is source/one side)
    p_catalog_pk                BIGINT NOT NULL,
    p_active                    BOOLEAN NOT NULL,
    p_version                   VARCHAR(255) NOT NULL,
    p_mimerootdirectory         VARCHAR(255),
    p_generationdate            TIMESTAMP,
    p_defaultcurrency_pk        BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_inclfreight                BOOLEAN NOT NULL,
    p_inclpacking                BOOLEAN NOT NULL,
    p_inclassurance              BOOLEAN NOT NULL,
    p_incldduty                 BOOLEAN NOT NULL,
    -- territories: TerritoryCollection, external/local collection type with persistence="property"; not persisted
    --   as a plain column in this simplified model (judgment call - see assumption #4)
    -- languages: LanguageCollection, external collection type with persistence="property"; not persisted as a
    --   plain column in this simplified model (judgment call - see assumption #4)
    p_generatorinfo              VARCHAR(255),
    p_categorysystemid          VARCHAR(255),
    -- categorySystemName: localized:java.lang.String, see CatalogVersionsLp
    -- categorySystemDescription: localized:java.lang.String, see CatalogVersionsLp
    -- rootCategories: CategoryList, not persisted as a column (dynamic, attributeHandler="catalogVersionRootCategoriesHandler")
    p_previousupdateversion     INTEGER,
    CONSTRAINT uq_catalogversions_p_version UNIQUE (p_version)
);
CREATE INDEX versionIDX_CatalogVersions ON CatalogVersions (p_version);
CREATE INDEX catalogIDX ON CatalogVersions (p_catalog_pk);
CREATE INDEX visibleIDX ON CatalogVersions (p_active);

CREATE TABLE CatalogVersionsLp (
    item_pk                     BIGINT NOT NULL,
    lang_pk                     BIGINT NOT NULL, -- FK to Language, external type
    p_categorysystemname        VARCHAR(255),
    p_categorysystemdescription VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype Category  (typecode 142)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Categories (
    pk                  BIGINT PRIMARY KEY,
    -- description: localized:java.lang.String, see CategoriesLp
    p_order              INTEGER,
    p_catalog_pk        BIGINT NOT NULL,
    p_catalogversion_pk BIGINT NOT NULL,
    -- normal: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    -- thumbnails: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    -- detail: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    -- logo: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    -- data_sheet: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    -- others: MediaCollection, not persisted as a plain column in this simplified model (judgment call - see assumption #4)
    p_thumbnail_pk      BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_picture_pk        BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- name: localized:java.lang.String, see CategoriesLp
    p_code              VARCHAR(255) NOT NULL,
    -- allSubcategories: CategoryCollection, not persisted as a column (dynamic, attributeHandler="categoryAllSubcategories")
    -- allSupercategories: CategoryCollection, not persisted as a column (dynamic, attributeHandler="categoryAllSupercategories")
    CONSTRAINT uq_categories_p_code UNIQUE (p_code)
);
CREATE INDEX codeIDX ON Categories (p_code);
CREATE INDEX versionIDX_Categories ON Categories (p_catalogversion_pk);
CREATE UNIQUE INDEX codeVersionIDX_Categories ON Categories (p_code, p_catalogversion_pk);

CREATE TABLE CategoriesLp (
    item_pk      BIGINT NOT NULL,
    lang_pk      BIGINT NOT NULL, -- FK to Language, external type
    p_description TEXT,
    p_name       VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ConfigurationCategory  -- extends Category
-- ----------------------------------------------------------------------------
CREATE TABLE ConfigurationCategory (
    pk BIGINT PRIMARY KEY
);

-- itemtype code="Product" (1st redeclaration): generate="false" -> no table (core-platform base type)
-- itemtype code="Media": generate="false" -> no table (core-platform base type)

-- ----------------------------------------------------------------------------
-- itemtype CatalogUnawareMedia  -- extends Media (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CatalogUnawareMedia (
    pk                  BIGINT PRIMARY KEY,
    p_catalogversion_pk BIGINT
);

-- itemtype code="Formatter": generate="false" -> no table
-- itemtype code="Document": generate="false" -> no table
-- itemtype code="MediaContainer": generate="false" -> no table
-- itemtype code="LogFile": generate="false" -> no table
-- itemtype code="Customer": generate="false" -> no table

-- ----------------------------------------------------------------------------
-- itemtype ProductReference  (typecode 606)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ProductReferences (
    pk               BIGINT PRIMARY KEY,
    p_qualifier      VARCHAR(255),
    p_target_pk      BIGINT NOT NULL,  -- external/core-platform type, table assumed to exist elsewhere
    p_quantity       INTEGER,
    p_referencetype  VARCHAR(100), -- FK -> ProductReferenceTypeEnum(code)
    p_icon_pk        BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    -- description: localized:java.lang.String, see ProductReferencesLp
    p_preselected    BOOLEAN NOT NULL,
    p_active         BOOLEAN NOT NULL,
    -- relation-derived (ProductReferenceRelation, no explicit <deployment>, one:many, source optional)
    p_source_pk      BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    CONSTRAINT uq_productreferences_p_qualifier UNIQUE (p_qualifier),
    CONSTRAINT uq_productreferences_p_target_pk UNIQUE (p_target_pk),
    CONSTRAINT uq_productreferences_p_referencetype UNIQUE (p_referencetype)
);
CREATE INDEX targetIDX ON ProductReferences (p_target_pk);
CREATE INDEX qualifierIDX ON ProductReferences (p_qualifier);

CREATE TABLE ProductReferencesLp (
    item_pk      BIGINT NOT NULL,
    lang_pk      BIGINT NOT NULL, -- FK to Language, external type
    p_description VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- itemtype code="CatalogOverview": generate="false" (ViewType) -> no table
-- itemtype code="DuplicateCatalogItemCodesView": generate="false" (ViewType) -> no table

-- ----------------------------------------------------------------------------
-- itemtype CompareCatalogVersionsCronJob  -- extends CronJob (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CompareCatalogVersionsCronJob (
    pk                             BIGINT PRIMARY KEY,
    p_processeditemscount           INTEGER NOT NULL,
    p_sourceversion_pk              BIGINT NOT NULL,
    p_targetversion_pk              BIGINT NOT NULL,
    p_missingproducts               INTEGER NOT NULL,
    p_newproducts                   INTEGER NOT NULL,
    p_maxpricetolerance             DECIMAL(19,4) NOT NULL,
    p_searchmissingproducts         BOOLEAN NOT NULL,
    p_searchmissingcategories       BOOLEAN NOT NULL,
    p_searchnewproducts             BOOLEAN NOT NULL,
    p_searchnewcategories           BOOLEAN NOT NULL,
    p_searchpricedifferences        BOOLEAN NOT NULL,
    p_overwriteproductapprovalstatus BOOLEAN NOT NULL,
    p_pricecomparecustomer_pk       BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    CONSTRAINT uq_ccvc_sourceversion UNIQUE (p_sourceversion_pk),
    CONSTRAINT uq_ccvc_targetversion UNIQUE (p_targetversion_pk),
    CONSTRAINT uq_ccvc_maxpricetolerance UNIQUE (p_maxpricetolerance)
);

-- ----------------------------------------------------------------------------
-- itemtype CompareCatalogVersionsJob  -- extends Job (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CompareCatalogVersionsJob (
    pk BIGINT PRIMARY KEY
);

-- ----------------------------------------------------------------------------
-- itemtype RemoveCatalogVersionCronJob  -- extends CronJob (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE RemoveCatalogVersionCronJob (
    pk                            BIGINT PRIMARY KEY,
    p_catalog_pk                  BIGINT NOT NULL,
    p_catalogversion_pk           BIGINT,
    p_dontremoveobjects           BOOLEAN NOT NULL,
    p_notremoveditems_pk          BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_totaldeleteitemcount        INTEGER,
    p_currentprocessingitemcount  INTEGER,
    CONSTRAINT uq_rcvc_catalog UNIQUE (p_catalog_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype RemoveCatalogVersionJob  -- extends Job (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE RemoveCatalogVersionJob (
    pk BIGINT PRIMARY KEY
);

-- itemtype code="AttributeDescriptor": generate="false" -> no table

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersionDifference  (typecode 615)  abstract  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CatVerDiffs (
    pk                  BIGINT PRIMARY KEY,
    p_sourceversion_pk  BIGINT NOT NULL,
    p_targetversion_pk  BIGINT NOT NULL,
    p_cronjob_pk        BIGINT NOT NULL,
    p_differencetext    TEXT,
    p_differencevalue   DECIMAL(19,4),
    CONSTRAINT uq_catverdiffs_sourceversion UNIQUE (p_sourceversion_pk),
    CONSTRAINT uq_catverdiffs_targetversion UNIQUE (p_targetversion_pk),
    CONSTRAINT uq_catverdiffs_cronjob UNIQUE (p_cronjob_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ProductCatalogVersionDifference  -- extends CatalogVersionDifference
-- ----------------------------------------------------------------------------
CREATE TABLE ProductCatalogVersionDifference (
    pk                  BIGINT PRIMARY KEY,
    p_sourceproduct_pk  BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_targetproduct_pk  BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_mode              VARCHAR(100) NOT NULL, -- FK -> ProductDifferenceMode(code)
    -- sourceProductApprovalStatus: ArticleApprovalStatus, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- targetProductApprovalStatus: ArticleApprovalStatus, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    CONSTRAINT uq_pcvd_sourceproduct UNIQUE (p_sourceproduct_pk),
    CONSTRAINT uq_pcvd_targetproduct UNIQUE (p_targetproduct_pk),
    CONSTRAINT uq_pcvd_mode UNIQUE (p_mode)
);

-- ----------------------------------------------------------------------------
-- itemtype CategoryCatalogVersionDifference  -- extends CatalogVersionDifference
-- ----------------------------------------------------------------------------
CREATE TABLE CategoryCatalogVersionDifference (
    pk                   BIGINT PRIMARY KEY,
    p_sourcecategory_pk  BIGINT,
    p_targetcategory_pk  BIGINT,
    p_mode               VARCHAR(100) NOT NULL, -- FK -> CategoryDifferenceMode(code)
    CONSTRAINT uq_ccvd_sourcecategory UNIQUE (p_sourcecategory_pk),
    CONSTRAINT uq_ccvd_targetcategory UNIQUE (p_targetcategory_pk),
    CONSTRAINT uq_ccvd_mode UNIQUE (p_mode)
);

-- ----------------------------------------------------------------------------
-- itemtype PreviewTicket  (typecode 667)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE PreviewTickets (
    pk                        BIGINT PRIMARY KEY,
    p_previewcatalogversion_pk BIGINT NOT NULL,
    p_validto                  TIMESTAMP NOT NULL,
    p_createdby_pk              BIGINT NOT NULL -- external/core-platform type, table assumed to exist elsewhere
    -- ticketCode: java.lang.String, not persisted as a column (dynamic, attributeHandler="previewTicketTicketCodeHandler")
);

-- itemtype code="User": generate="false" -> no table

-- ----------------------------------------------------------------------------
-- itemtype VariantType  -- extends ComposedType (generate="false" for ComposedType; external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE VariantType (
    pk BIGINT PRIMARY KEY
    -- superType: ComposedType, persistence type="cmp" (component-mapped); not persisted as a plain column here
    --   (judgment call - see assumption #3)
    -- variantAttributes: VACollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- validProductBaseTypes: ComposedTypeCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
);

-- ----------------------------------------------------------------------------
-- itemtype VariantAttributeDescriptor  -- extends AttributeDescriptor (generate="false"; external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE VariantAttributeDescriptor (
    pk         BIGINT PRIMARY KEY,
    -- enclosingType: VariantType, persistence type="cmp" (component-mapped); not persisted as a plain column here
    --   (judgment call - see assumption #3)
    p_position INTEGER
);

-- itemtype code="Product" (2nd redeclaration): generate="false" -> no table

-- ----------------------------------------------------------------------------
-- itemtype VariantProduct  -- extends Product (generate="false"; external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE VariantProduct (
    pk               BIGINT PRIMARY KEY,
    -- relation-derived (Product2VariantRelation, no explicit <deployment>, one:many)
    p_baseproduct_pk BIGINT NOT NULL   -- external/core-platform type, table assumed to exist elsewhere
);

-- ############################################################################
-- typegroup "sync"
-- ############################################################################

-- itemtype code="ExecutedPublicationsView": generate="false" (ViewType) -> no table
-- itemtype code="ModifiedCatalogItemsView": generate="false" (ViewType) -> no table

-- ----------------------------------------------------------------------------
-- itemtype ItemSyncDescriptor  -- extends ChangeDescriptor (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ItemSyncDescriptor (
    pk               BIGINT PRIMARY KEY,
    p_cronjob_pk     BIGINT NOT NULL,
    p_targetitem_pk  BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_done           BOOLEAN NOT NULL,
    p_copiedimplicitely BOOLEAN NOT NULL
);
CREATE INDEX doneIDX ON ItemSyncDescriptor (p_done);

-- ----------------------------------------------------------------------------
-- itemtype SyncItemCronJob  -- extends CronJob (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE SyncItemCronJob (
    pk                       BIGINT PRIMARY KEY,
    p_job_pk                 BIGINT NOT NULL,
    p_changerecordingenabled BOOLEAN,
    p_forceupdate            BOOLEAN NOT NULL,
    -- pendingItems: ItemCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- finishedItems: ItemCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_createsavedvalues      BOOLEAN NOT NULL,
    p_fullsync               BOOLEAN NOT NULL,
    p_abortoncollidingsync   BOOLEAN,
    CONSTRAINT uq_syncitemcronjob_job UNIQUE (p_job_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype SyncItemJob  -- extends Job (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE SyncItemJob (
    pk                          BIGINT PRIMARY KEY,
    p_code                      VARCHAR(255),
    p_exclusivemode             BOOLEAN NOT NULL,
    p_syncprincipalsonly        BOOLEAN NOT NULL,
    p_createnewitems            BOOLEAN NOT NULL,
    p_removemissingitems        BOOLEAN NOT NULL,
    -- executions: SyncItemCronJobCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    p_syncorder                 INTEGER,
    -- exportAttributeDescriptors: SelectedAttributeDescriptorMapType (maptype), persistence="jalo"; not persisted (see assumption #5)
    -- syncAttributeConfigurations: SyncAttributeConfigCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- effectiveSyncLanguages: LanguageCollection, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- relation-derived (CatalogVersion2Synchronizations, no explicit <deployment>, one:many)
    p_sourceversion_pk          BIGINT NOT NULL,
    -- relation-derived (CatalogVersion2IncomingSynchronizations, no explicit <deployment>, one:many)
    p_targetversion_pk          BIGINT NOT NULL,
    CONSTRAINT uq_syncitemjob_code UNIQUE (p_code)
);

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersionSyncCronJob  -- extends SyncItemCronJob
-- ----------------------------------------------------------------------------
CREATE TABLE CatalogVersionSyncCronJob (
    pk                        BIGINT PRIMARY KEY,
    p_activecronjobhistory_pk BIGINT,
    p_statusmessage           VARCHAR(255)
);

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersionSyncCronJobHistory  (typecode 523)  -- extends CronJobHistory (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CVSyncCronJobHistories (
    pk                     BIGINT PRIMARY KEY,
    p_processeditemscount  INTEGER,
    p_scheduleditemscount  INTEGER,
    p_dumpeditemscount     INTEGER,
    p_fullsync             BOOLEAN NOT NULL
);

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersionSyncJob  -- extends SyncItemJob
-- ----------------------------------------------------------------------------
CREATE TABLE CatalogVersionSyncJob (
    pk                     BIGINT PRIMARY KEY,
    p_copycachesize        INTEGER,
    p_enabletransactions   BOOLEAN NOT NULL,
    p_maxthreads           INTEGER,
    p_maxschedulerthreads  INTEGER
);

-- ----------------------------------------------------------------------------
-- itemtype CatalogVersionSyncScheduleMedia  -- extends Media (generate="false"; external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE CatalogVersionSyncScheduleMedia (
    pk                   BIGINT PRIMARY KEY,
    p_scheduledcount     INTEGER,
    p_catalogversion_pk  BIGINT,
    -- relation-derived (SyncJobScheduleMediaRelation, no explicit <deployment>, one:many)
    p_cronjob_pk         BIGINT NOT NULL
);

-- ----------------------------------------------------------------------------
-- itemtype SyncAttributeDescriptorConfig  (typecode 620)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE SynAttCfg (
    pk                       BIGINT PRIMARY KEY,
    p_syncjob_pk              BIGINT NOT NULL,
    p_attributedescriptor_pk  BIGINT NOT NULL,  -- external/core-platform type, table assumed to exist elsewhere
    p_includedinsync          BOOLEAN NOT NULL,
    p_copybyvalue              BOOLEAN NOT NULL,
    p_untranslatable           BOOLEAN NOT NULL,
    p_translatevalue            BOOLEAN NOT NULL,
    -- presetValue: java.lang.Object, no columntype hint given; mapped to TEXT (judgment call - see assumption #12)
    p_presetvalue               TEXT,
    p_partiallytranslatable    BOOLEAN
);
CREATE INDEX jobIdx ON SynAttCfg (p_syncjob_pk);
CREATE INDEX attrIdx ON SynAttCfg (p_attributedescriptor_pk);

-- ----------------------------------------------------------------------------
-- itemtype ItemSyncTimestamp  (typecode 619)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ItemSyncTimestamps (
    pk                                BIGINT PRIMARY KEY,
    p_syncjob_pk                       BIGINT,
    p_sourceitem_pk                    BIGINT NOT NULL,  -- external/core-platform type, table assumed to exist elsewhere
    p_targetitem_pk                    BIGINT NOT NULL,  -- external/core-platform type, table assumed to exist elsewhere
    p_sourceversion_pk                 BIGINT NOT NULL,
    p_targetversion_pk                 BIGINT NOT NULL,
    p_lastsyncsourcemodifiedtime       TIMESTAMP,
    p_lastsynctime                     TIMESTAMP,
    p_pendingattributesownerjob_pk     BIGINT,
    p_pendingattributesscheduledturn   INTEGER,
    p_pendingattributequalifiers       TEXT
    -- outdated: java.lang.Boolean, not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
    -- pendingAttributes: attributeSet (jalo-only pseudo type), not persisted as a column (dynamic/jalo, handled via relation or attribute handler)
);
CREATE UNIQUE INDEX syncIDX ON ItemSyncTimestamps (p_sourceitem_pk, p_targetversion_pk, p_syncjob_pk);
CREATE INDEX srcIDX ON ItemSyncTimestamps (p_sourceitem_pk);
CREATE INDEX tgtIDX ON ItemSyncTimestamps (p_targetitem_pk);
CREATE INDEX jobIDX ON ItemSyncTimestamps (p_syncjob_pk);
CREATE INDEX srcVerIDX ON ItemSyncTimestamps (p_sourceversion_pk);
CREATE INDEX tgtVerIDX ON ItemSyncTimestamps (p_targetversion_pk);

-- itemtype code="ItemTargetVersionView": generate="false" (ViewType) -> no table
-- itemtype code="ItemSourceVersionView": generate="false" (ViewType) -> no table

-- ############################################################################
-- typegroup "classification"
-- ############################################################################

-- ----------------------------------------------------------------------------
-- itemtype ClassificationSystem  -- extends Catalog
-- ----------------------------------------------------------------------------
CREATE TABLE ClassificationSystem (
    pk BIGINT PRIMARY KEY
    -- catalogVersions: ClassificationSystemVersionCollection, persistence="jalo"; not persisted as a column
);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationSystemVersion  -- extends CatalogVersion
-- ----------------------------------------------------------------------------
CREATE TABLE ClassificationSystemVersion (
    pk           BIGINT PRIMARY KEY,
    p_catalog_pk BIGINT NOT NULL,
    CONSTRAINT uq_csv_catalog UNIQUE (p_catalog_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationClass  -- extends Category
-- ----------------------------------------------------------------------------
CREATE TABLE ClassificationClass (
    pk                    BIGINT PRIMARY KEY,
    p_catalogversion_pk   BIGINT NOT NULL,
    p_externalid          VARCHAR(255),
    p_revision            VARCHAR(255),
    p_showemptyattributes BOOLEAN NOT NULL,
    -- declaredClassificationAttributes: ClassificationAttributeList, persistence="jalo"; not persisted as a column
    -- inheritedClassificationAttributes: ClassificationAttributeList, persistence="jalo"; not persisted as a column
    -- classificationAttributes: ClassificationAttributeList, persistence="jalo"; not persisted as a column
    -- declaredClassificationAttributeAssignments: ClassificationAttributeAssignmentList, persistence="jalo"; not persisted as a column
    p_hmcxml              TEXT,
    -- allClassificationAttributeAssignments: ClassificationAttributeAssignmentList, persistence="dynamic"; not persisted as a column
    CONSTRAINT uq_classificationclass_catalogversion UNIQUE (p_catalogversion_pk)
);
CREATE INDEX extID_ClassificationClass ON ClassificationClass (p_externalid);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationKeyword  -- extends Keyword
-- ----------------------------------------------------------------------------
CREATE TABLE ClassificationKeyword (
    pk                  BIGINT PRIMARY KEY,
    p_externalid        VARCHAR(255),
    p_catalog_pk        BIGINT NOT NULL,
    p_catalogversion_pk BIGINT NOT NULL,
    CONSTRAINT uq_classificationkeyword_catalogversion UNIQUE (p_catalogversion_pk)
);
CREATE INDEX extIDX_ClassificationKeyword ON ClassificationKeyword (p_externalid);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationAttributeUnit  (typecode 612)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ClAttrUnt (
    pk                   BIGINT PRIMARY KEY,
    p_systemversion_pk   BIGINT NOT NULL,
    p_code               VARCHAR(255) NOT NULL,
    -- name: localized:java.lang.String, see ClAttrUntLp
    p_externalid         VARCHAR(255),
    p_symbol             VARCHAR(255) NOT NULL,
    p_unittype           VARCHAR(255),
    p_conversionfactor   DECIMAL(19,4),
    -- convertibleUnits: ClassificationAttributeUnitSet, persistence="jalo"; not persisted as a column
    CONSTRAINT uq_clattrunt_systemversion UNIQUE (p_systemversion_pk),
    CONSTRAINT uq_clattrunt_code UNIQUE (p_code),
    CONSTRAINT uq_clattrunt_unittype UNIQUE (p_unittype)
);
CREATE INDEX sysVer_ClAttrUnt ON ClAttrUnt (p_systemversion_pk);
CREATE INDEX codeIdx_ClAttrUnt ON ClAttrUnt (p_code);
CREATE INDEX extID_ClAttrUnt ON ClAttrUnt (p_externalid);

CREATE TABLE ClAttrUntLp (
    item_pk  BIGINT NOT NULL,
    lang_pk  BIGINT NOT NULL, -- FK to Language, external type
    p_name   VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ClassAttributeAssignment  (typecode 610)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Cat2AttrRel (
    pk                             BIGINT PRIMARY KEY,
    p_classificationclass_pk       BIGINT NOT NULL,
    p_classificationattribute_pk   BIGINT NOT NULL,
    -- description: localized:java.lang.String, see Cat2AttrRelLp
    p_systemversion_pk             BIGINT,
    p_position                     INTEGER,
    p_externalid                   VARCHAR(255),
    p_unit_pk                      BIGINT,
    p_mandatory                    BOOLEAN NOT NULL,
    p_localized                    BOOLEAN NOT NULL,
    p_range                        BOOLEAN NOT NULL,
    p_multivalued                  BOOLEAN NOT NULL,
    p_searchable                   BOOLEAN NOT NULL,
    p_attributetype                VARCHAR(100), -- FK -> ClassificationAttributeTypeEnum(code)
    p_referencetype_pk             BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_referenceincludessubtypes    BOOLEAN,
    p_formatdefinition             VARCHAR(255),
    p_listable                     BOOLEAN NOT NULL,
    p_comparable                   BOOLEAN NOT NULL,
    p_visibility                   VARCHAR(100), -- FK -> ClassificationAttributeVisibilityEnum(code)
    -- attributeValues: ClassificationAttributeValueList, persistence="jalo"; not persisted as a column
    -- attributeValueDisplayString: localized:java.lang.String AND persistence="jalo"; jalo takes precedence over
    --   localized placement here (judgment call - see assumption re: jalo vs. Lp table), so NOT materialized in
    --   Cat2AttrRelLp either
    CONSTRAINT uq_cat2attrrel_class UNIQUE (p_classificationclass_pk),
    CONSTRAINT uq_cat2attrrel_attribute UNIQUE (p_classificationattribute_pk),
    CONSTRAINT uq_cat2attrrel_systemversion UNIQUE (p_systemversion_pk)
);
CREATE INDEX sysVer_Cat2AttrRel ON Cat2AttrRel (p_systemversion_pk);
CREATE INDEX relSrcIDX ON Cat2AttrRel (p_classificationclass_pk);
CREATE INDEX idIDX_Cat2AttrRel ON Cat2AttrRel (p_externalid);
CREATE INDEX relTgtIDX ON Cat2AttrRel (p_classificationattribute_pk);
CREATE INDEX posIdx ON Cat2AttrRel (p_position);

CREATE TABLE Cat2AttrRelLp (
    item_pk       BIGINT NOT NULL,
    lang_pk       BIGINT NOT NULL, -- FK to Language, external type
    p_description VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationAttribute  (typecode 607)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ClassificationAttrs (
    pk                  BIGINT PRIMARY KEY,
    p_systemversion_pk  BIGINT NOT NULL,
    p_code              VARCHAR(255) NOT NULL,
    p_externalid        VARCHAR(255),
    -- name: localized:java.lang.String, see ClassificationAttrsLp
    -- classes: ClassificationClassList, persistence="jalo"; not persisted as a column
    -- defaultAttributeValues: ClassificationAttributeValueList, persistence="jalo"; not persisted as a column
    CONSTRAINT uq_classificationattrs_systemversion UNIQUE (p_systemversion_pk),
    CONSTRAINT uq_classificationattrs_code UNIQUE (p_code)
);
CREATE INDEX sysVer_ClassificationAttrs ON ClassificationAttrs (p_systemversion_pk);
CREATE INDEX code_ClassificationAttrs ON ClassificationAttrs (p_code);
CREATE INDEX idIDX_ClassificationAttrs ON ClassificationAttrs (p_externalid);

CREATE TABLE ClassificationAttrsLp (
    item_pk  BIGINT NOT NULL,
    lang_pk  BIGINT NOT NULL, -- FK to Language, external type
    p_name   VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype ClassificationAttributeValue  (typecode 608)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ClassAttrValues (
    pk                  BIGINT PRIMARY KEY,
    p_code              VARCHAR(255) NOT NULL,
    p_externalid        VARCHAR(255),
    -- name: localized:java.lang.String, see ClassAttrValuesLp
    p_systemversion_pk  BIGINT NOT NULL,
    CONSTRAINT uq_classattrvalues_code UNIQUE (p_code),
    CONSTRAINT uq_classattrvalues_systemversion UNIQUE (p_systemversion_pk)
);
CREATE INDEX sysVer_ClassAttrValues ON ClassAttrValues (p_systemversion_pk);
CREATE INDEX code_ClassAttrValues ON ClassAttrValues (p_code);
CREATE INDEX idIDX_ClassAttrValues ON ClassAttrValues (p_externalid);
CREATE UNIQUE INDEX codeVersionIDX_ClassAttrValues ON ClassAttrValues (p_code, p_systemversion_pk);

CREATE TABLE ClassAttrValuesLp (
    item_pk  BIGINT NOT NULL,
    lang_pk  BIGINT NOT NULL, -- FK to Language, external type
    p_name   VARCHAR(255),
    PRIMARY KEY (item_pk, lang_pk)
);

-- ----------------------------------------------------------------------------
-- itemtype AttributeValueAssignment  (typecode 609)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE Attr2ValueRel (
    pk                        BIGINT PRIMARY KEY,
    p_value_pk                 BIGINT NOT NULL,
    p_attributeassignment_pk   BIGINT,
    p_attribute_pk              BIGINT,
    p_systemversion_pk          BIGINT,
    p_position                  INTEGER,
    p_externalid                 VARCHAR(255),
    CONSTRAINT uq_attr2valuerel_value UNIQUE (p_value_pk),
    CONSTRAINT uq_attr2valuerel_attributeassignment UNIQUE (p_attributeassignment_pk),
    CONSTRAINT uq_attr2valuerel_attribute UNIQUE (p_attribute_pk)
);
CREATE INDEX sysVer_Attr2ValueRel ON Attr2ValueRel (p_systemversion_pk);
CREATE INDEX catRelIDX ON Attr2ValueRel (p_attributeassignment_pk);
CREATE INDEX idIDX_Attr2ValueRel ON Attr2ValueRel (p_externalid);
CREATE INDEX valIDX ON Attr2ValueRel (p_value_pk);
CREATE INDEX attrIDX ON Attr2ValueRel (p_attribute_pk);

-- ----------------------------------------------------------------------------
-- itemtype ProductFeature  (typecode 611)  -- extends GenericItem (external/core-platform type)
-- ----------------------------------------------------------------------------
CREATE TABLE ProductFeatures (
    pk                                   BIGINT PRIMARY KEY,
    p_qualifier                          VARCHAR(255) NOT NULL,
    p_classificationattributeassignment_pk BIGINT NOT NULL,
    p_language_pk                        BIGINT,   -- external/core-platform type, table assumed to exist elsewhere
    p_valueposition                      INTEGER,
    p_featureposition                    INTEGER,
    p_valuetype                          INTEGER,
    p_stringvalue                        TEXT,
    p_booleanvalue                       BOOLEAN,
    -- numberValue: java.math.BigDecimal, not covered by the given type-mapping rules; mapped like Double/Float to
    --   DECIMAL(19,4) (judgment call - see assumption #12)
    p_numbervalue                        DECIMAL(19,4),
    -- rawValue: java.lang.Object with columntype hint "java.io.Serializable" (oracle: BLOB); mapped to BYTEA
    --   (judgment call - see assumption #12)
    p_rawvalue                           BYTEA,
    -- value: java.lang.Object, not persisted as a column (dynamic, jalo accessor)
    p_unit_pk                            BIGINT,
    p_valuedetails                       VARCHAR(255),
    p_description                        VARCHAR(255),
    -- relation-derived (Product2FeatureRelation, no explicit <deployment>, one:many, source unique+optional=false)
    p_product_pk                         BIGINT NOT NULL,   -- external/core-platform type, table assumed to exist elsewhere
    CONSTRAINT uq_qualifier_productfeatures UNIQUE (p_qualifier),
    CONSTRAINT uq_language_productfeatures UNIQUE (p_language_pk),
    CONSTRAINT uq_valueposition_productfeatures UNIQUE (p_valueposition),
    CONSTRAINT uq_unit_productfeatures UNIQUE (p_unit_pk),
    CONSTRAINT uq_product_productfeatures UNIQUE (p_product_pk)
);
CREATE INDEX featureIDX ON ProductFeatures (p_product_pk);
CREATE INDEX featureIDX2 ON ProductFeatures (p_qualifier);
CREATE INDEX featureIDX3 ON ProductFeatures (p_classificationattributeassignment_pk);

-- itemtype code="ImpExMedia": generate="false" -> no table


-- ============================================================================
-- SECTION 4: RELATION LINK TABLES
-- (many:many relations, and all relations carrying an explicit <deployment>;
--  one:many relations without an explicit <deployment> were folded into a
--  FK column on the "many" side's table in section 2 instead - see the
--  "relation-derived" comments above)
-- ============================================================================

-- relation Product2KeywordRelation (typecode 604): Keyword(keywords, many, ordered) <-> Product(products, many)
CREATE TABLE Prod2KeywordRel (
    source_pk  BIGINT NOT NULL,   -- -> Keywords(pk)
    target_pk  BIGINT NOT NULL,   -- -> Product(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,           -- source side (keywords) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation Category2KeywordRelation (typecode 605): Category(categories, many) <-> Keyword(keywords, many, ordered)
CREATE TABLE Cat2KeywordRel (
    source_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    target_pk  BIGINT NOT NULL,   -- -> Keywords(pk)
    position   INTEGER,           -- target side (keywords) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation Category2PrincipalRelation (typecode 613): Category(accessibleCategories, many) <-> Principal(allowedPrincipals, many, ordered)
CREATE TABLE Cat2PrincRel (
    source_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    target_pk  BIGINT NOT NULL,   -- -> Principal(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,           -- target side (allowedPrincipals) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation Principal2WriteableCatalogVersionRelation (typecode 617): Principal(writePrincipals, many, ordered) <-> CatalogVersion(writableCatalogVersions, many, ordered)
CREATE TABLE Pcp2WrtbleCVRel (
    source_pk  BIGINT NOT NULL,   -- -> Principal(pk), external/core-platform type, table assumed to exist elsewhere
    target_pk  BIGINT NOT NULL,   -- -> CatalogVersions(pk)
    position   INTEGER,
    PRIMARY KEY (source_pk, target_pk)
);

-- relation Principal2ReadableCatalogVersionRelation (typecode 618): Principal(readPrincipals, many, ordered) <-> CatalogVersion(readableCatalogVersions, many, ordered)
CREATE TABLE Pcpl2RdbleCVRel (
    source_pk  BIGINT NOT NULL,   -- -> Principal(pk), external/core-platform type, table assumed to exist elsewhere
    target_pk  BIGINT NOT NULL,   -- -> CatalogVersions(pk)
    position   INTEGER,
    PRIMARY KEY (source_pk, target_pk)
);

-- relation SyncJob2TypeRel (typecode 621): SyncItemJob(syncJobs, many) <-> ComposedType(rootTypes, many, ordered)
CREATE TABLE SyncJob2TypeRel (
    source_pk  BIGINT NOT NULL,   -- -> SyncItemJob(pk)
    target_pk  BIGINT NOT NULL,   -- -> ComposedType(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,           -- target side (rootTypes) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation SyncJob2LangRel (typecode 622): SyncItemJob(syncJobs, many) <-> Language(syncLanguages, many, set, unordered)
CREATE TABLE SyncJob2LangRel (
    source_pk  BIGINT NOT NULL,   -- -> SyncItemJob(pk)
    target_pk  BIGINT NOT NULL,   -- -> Language(pk), external/core-platform type, table assumed to exist elsewhere
    PRIMARY KEY (source_pk, target_pk)
);

-- relation SyncItemJob2Principal (typecode 623): SyncItemJob(syncJobs, many, ordered) <-> Principal(syncPrincipals, many, ordered)
CREATE TABLE SyncJob2PcplRel (
    source_pk  BIGINT NOT NULL,   -- -> SyncItemJob(pk)
    target_pk  BIGINT NOT NULL,   -- -> Principal(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,
    PRIMARY KEY (source_pk, target_pk)
);

-- relation CategoryProductRelation (typecode 143): Category(supercategories, many) <-> Product(products, many, ordered)
CREATE TABLE Cat2ProdRel (
    source_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    target_pk  BIGINT NOT NULL,   -- -> Product(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,           -- target side (products) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation CategoryCategoryRelation (typecode 144): Category(supercategories, many, ordered) <-> Category(categories, many, ordered) [self many:many]
CREATE TABLE Cat2CatRel (
    source_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    target_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    position   INTEGER,
    PRIMARY KEY (source_pk, target_pk)
);

-- relation CategoryMediaRelation (typecode 145): Category(supercategories, many) <-> Media(medias, many, ordered)
CREATE TABLE Cat2MedRel (
    source_pk  BIGINT NOT NULL,   -- -> Categories(pk)
    target_pk  BIGINT NOT NULL,   -- -> Media(pk), external/core-platform type, table assumed to exist elsewhere
    position   INTEGER,           -- target side (medias) is ordered
    PRIMARY KEY (source_pk, target_pk)
);

-- relation DependentCatalogVersionSyncJobRelation (typecode 624): CatalogVersionSyncJob(dependentSyncJobs, many, set)
--   <-> CatalogVersionSyncJob(dependsOnSyncJobs, many, set) [self many:many]
-- NOTE / JUDGMENT CALL: the source XML declares <deployment table="CatalogVersionSyncJob" .../> for this relation,
--   which is IDENTICAL to the table name the CatalogVersionSyncJob itemtype itself resolves to (it has no explicit
--   <deployment> of its own, so per the naming rule it defaults to its item-type code "CatalogVersionSyncJob").
--   That is a genuine name collision in the source model as given. To keep this a valid, unambiguous DDL script the
--   link table below has been renamed to "CatalogVersionSyncJob_LinkRel" - flagged in the final report.
CREATE TABLE CatalogVersionSyncJob_LinkRel (
    source_pk  BIGINT NOT NULL,   -- -> CatalogVersionSyncJob(pk)
    target_pk  BIGINT NOT NULL,   -- -> CatalogVersionSyncJob(pk)
    PRIMARY KEY (source_pk, target_pk)
);


-- ============================================================================
-- SECTION 5: FOREIGN KEYS
-- All item-reference / enum-reference / relation-derived / link-table /
-- Lp-table foreign keys are declared here so that table-creation order in
-- sections 1-4 never has to worry about forward references.
-- ============================================================================

-- Products
ALTER TABLE Products ADD CONSTRAINT fk_products_unit FOREIGN KEY (p_unit_pk) REFERENCES Unit(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_thumbnail FOREIGN KEY (p_thumbnail_pk) REFERENCES Media(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_picture FOREIGN KEY (p_picture_pk) REFERENCES Media(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
ALTER TABLE Products ADD CONSTRAINT fk_products_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE Products ADD CONSTRAINT fk_products_approvalstatus FOREIGN KEY (p_approvalstatus) REFERENCES ArticleApprovalStatus(code);
ALTER TABLE Products ADD CONSTRAINT fk_products_contentunit FOREIGN KEY (p_contentunit_pk) REFERENCES Unit(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_varianttype FOREIGN KEY (p_varianttype_pk) REFERENCES VariantType(pk);
ALTER TABLE Products ADD CONSTRAINT fk_products_europe1pricefactory_ppg FOREIGN KEY (p_europe1pricefactory_ppg_pk) REFERENCES ProductPriceGroup(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_europe1pricefactory_ptg FOREIGN KEY (p_europe1pricefactory_ptg_pk) REFERENCES ProductTaxGroup(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE Products ADD CONSTRAINT fk_products_europe1pricefactory_pdg FOREIGN KEY (p_europe1pricefactory_pdg_pk) REFERENCES ProductDiscountGroup(pk); -- external/core-platform type, table assumed to exist elsewhere
ALTER TABLE ProductsLp ADD CONSTRAINT fk_productslp_item FOREIGN KEY (item_pk) REFERENCES Products(pk);

-- Catalogs
ALTER TABLE Catalogs ADD CONSTRAINT fk_catalogs_activecatalogversion FOREIGN KEY (p_activecatalogversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE Catalogs ADD CONSTRAINT fk_catalogs_supplier FOREIGN KEY (p_supplier_pk) REFERENCES Company(pk);
ALTER TABLE Catalogs ADD CONSTRAINT fk_catalogs_buyer FOREIGN KEY (p_buyer_pk) REFERENCES Company(pk);
ALTER TABLE CatalogsLp ADD CONSTRAINT fk_catalogslp_item FOREIGN KEY (item_pk) REFERENCES Catalogs(pk);

-- ConfiguratorSettings
ALTER TABLE ConfiguratorSettings ADD CONSTRAINT fk_configuratorsettings_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE ConfiguratorSettings ADD CONSTRAINT fk_configuratorsettings_configuratortype FOREIGN KEY (p_configuratortype) REFERENCES ConfiguratorType(code);
ALTER TABLE ConfiguratorSettings ADD CONSTRAINT fk_configuratorsettings_configurationcategory FOREIGN KEY (p_configurationcategory_pk) REFERENCES ConfigurationCategory(pk);

-- AbstrCfgProductInfo
ALTER TABLE AbstrCfgProductInfo ADD CONSTRAINT fk_abstrcfgproductinfo_productinfostatus FOREIGN KEY (p_productinfostatus) REFERENCES ProductInfoStatus(code);
ALTER TABLE AbstrCfgProductInfo ADD CONSTRAINT fk_abstrcfgproductinfo_configuratortype FOREIGN KEY (p_configuratortype) REFERENCES ConfiguratorType(code);
-- external/core-platform type (AbstractOrderEntry), table assumed to exist elsewhere:
ALTER TABLE AbstrCfgProductInfo ADD CONSTRAINT fk_abstrcfgproductinfo_orderentry FOREIGN KEY (p_orderentry_pk) REFERENCES AbstractOrderEntry(pk);

-- Keywords
-- external/core-platform type (Language), table assumed to exist elsewhere:
ALTER TABLE Keywords ADD CONSTRAINT fk_keywords_language FOREIGN KEY (p_language_pk) REFERENCES Language(pk);
ALTER TABLE Keywords ADD CONSTRAINT fk_keywords_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
ALTER TABLE Keywords ADD CONSTRAINT fk_keywords_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);

-- Company
-- external/core-platform type (Address), table assumed to exist elsewhere:
ALTER TABLE Company ADD CONSTRAINT fk_company_shippingaddress FOREIGN KEY (p_shippingaddress_pk) REFERENCES Address(pk);
ALTER TABLE Company ADD CONSTRAINT fk_company_unloadingaddress FOREIGN KEY (p_unloadingaddress_pk) REFERENCES Address(pk);
ALTER TABLE Company ADD CONSTRAINT fk_company_billingaddress FOREIGN KEY (p_billingaddress_pk) REFERENCES Address(pk);
ALTER TABLE Company ADD CONSTRAINT fk_company_contactaddress FOREIGN KEY (p_contactaddress_pk) REFERENCES Address(pk);
-- external/core-platform type (User), table assumed to exist elsewhere:
ALTER TABLE Company ADD CONSTRAINT fk_company_contact FOREIGN KEY (p_contact_pk) REFERENCES User(pk);
ALTER TABLE Company ADD CONSTRAINT fk_company_responsiblecompany FOREIGN KEY (p_responsiblecompany_pk) REFERENCES Company(pk);
-- external/core-platform type (Country), table assumed to exist elsewhere:
ALTER TABLE Company ADD CONSTRAINT fk_company_country FOREIGN KEY (p_country_pk) REFERENCES Country(pk);
ALTER TABLE Company ADD CONSTRAINT fk_company_lineofbuisness FOREIGN KEY (p_lineofbuisness) REFERENCES LineOfBusiness(code);

-- Agreements
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_buyer FOREIGN KEY (p_buyer_pk) REFERENCES Company(pk);
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_supplier FOREIGN KEY (p_supplier_pk) REFERENCES Company(pk);
-- external/core-platform type (User), table assumed to exist elsewhere:
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_buyercontact FOREIGN KEY (p_buyercontact_pk) REFERENCES User(pk);
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_suppliercontact FOREIGN KEY (p_suppliercontact_pk) REFERENCES User(pk);
-- external/core-platform type (Currency), table assumed to exist elsewhere:
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_currency FOREIGN KEY (p_currency_pk) REFERENCES Currency(pk);
ALTER TABLE Agreements ADD CONSTRAINT fk_agreements_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);

-- CatalogVersions
ALTER TABLE CatalogVersions ADD CONSTRAINT fk_catalogversions_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
-- external/core-platform type (Currency), table assumed to exist elsewhere:
ALTER TABLE CatalogVersions ADD CONSTRAINT fk_catalogversions_defaultcurrency FOREIGN KEY (p_defaultcurrency_pk) REFERENCES Currency(pk);
ALTER TABLE CatalogVersionsLp ADD CONSTRAINT fk_catalogversionslp_item FOREIGN KEY (item_pk) REFERENCES CatalogVersions(pk);

-- Categories
ALTER TABLE Categories ADD CONSTRAINT fk_categories_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
ALTER TABLE Categories ADD CONSTRAINT fk_categories_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);
-- external/core-platform type (Media), table assumed to exist elsewhere:
ALTER TABLE Categories ADD CONSTRAINT fk_categories_thumbnail FOREIGN KEY (p_thumbnail_pk) REFERENCES Media(pk);
ALTER TABLE Categories ADD CONSTRAINT fk_categories_picture FOREIGN KEY (p_picture_pk) REFERENCES Media(pk);
ALTER TABLE CategoriesLp ADD CONSTRAINT fk_categorieslp_item FOREIGN KEY (item_pk) REFERENCES Categories(pk);

-- CatalogUnawareMedia
ALTER TABLE CatalogUnawareMedia ADD CONSTRAINT fk_catalogunawaremedia_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);

-- ProductReferences
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE ProductReferences ADD CONSTRAINT fk_productreferences_target FOREIGN KEY (p_target_pk) REFERENCES Products(pk);
ALTER TABLE ProductReferences ADD CONSTRAINT fk_productreferences_referencetype FOREIGN KEY (p_referencetype) REFERENCES ProductReferenceTypeEnum(code);
-- external/core-platform type (Media), table assumed to exist elsewhere:
ALTER TABLE ProductReferences ADD CONSTRAINT fk_productreferences_icon FOREIGN KEY (p_icon_pk) REFERENCES Media(pk);
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE ProductReferences ADD CONSTRAINT fk_productreferences_source FOREIGN KEY (p_source_pk) REFERENCES Products(pk);
ALTER TABLE ProductReferencesLp ADD CONSTRAINT fk_productreferenceslp_item FOREIGN KEY (item_pk) REFERENCES ProductReferences(pk);

-- CompareCatalogVersionsCronJob
ALTER TABLE CompareCatalogVersionsCronJob ADD CONSTRAINT fk_ccvcj_sourceversion FOREIGN KEY (p_sourceversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE CompareCatalogVersionsCronJob ADD CONSTRAINT fk_ccvcj_targetversion FOREIGN KEY (p_targetversion_pk) REFERENCES CatalogVersions(pk);
-- external/core-platform type (User), table assumed to exist elsewhere:
ALTER TABLE CompareCatalogVersionsCronJob ADD CONSTRAINT fk_ccvcj_pricecomparecustomer FOREIGN KEY (p_pricecomparecustomer_pk) REFERENCES User(pk);

-- RemoveCatalogVersionCronJob
ALTER TABLE RemoveCatalogVersionCronJob ADD CONSTRAINT fk_rcvcj_catalog FOREIGN KEY (p_catalog_pk) REFERENCES Catalogs(pk);
ALTER TABLE RemoveCatalogVersionCronJob ADD CONSTRAINT fk_rcvcj_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);
-- external/core-platform type (ImpExMedia, generate="false" in this file), table assumed to exist elsewhere:
ALTER TABLE RemoveCatalogVersionCronJob ADD CONSTRAINT fk_rcvcj_notremoveditems FOREIGN KEY (p_notremoveditems_pk) REFERENCES ImpexMedia(pk);

-- CatVerDiffs
ALTER TABLE CatVerDiffs ADD CONSTRAINT fk_catverdiffs_sourceversion FOREIGN KEY (p_sourceversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE CatVerDiffs ADD CONSTRAINT fk_catverdiffs_targetversion FOREIGN KEY (p_targetversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE CatVerDiffs ADD CONSTRAINT fk_catverdiffs_cronjob FOREIGN KEY (p_cronjob_pk) REFERENCES CompareCatalogVersionsCronJob(pk);

-- ProductCatalogVersionDifference
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE ProductCatalogVersionDifference ADD CONSTRAINT fk_pcvd_sourceproduct FOREIGN KEY (p_sourceproduct_pk) REFERENCES Products(pk);
ALTER TABLE ProductCatalogVersionDifference ADD CONSTRAINT fk_pcvd_targetproduct FOREIGN KEY (p_targetproduct_pk) REFERENCES Products(pk);
ALTER TABLE ProductCatalogVersionDifference ADD CONSTRAINT fk_pcvd_mode FOREIGN KEY (p_mode) REFERENCES ProductDifferenceMode(code);

-- CategoryCatalogVersionDifference
ALTER TABLE CategoryCatalogVersionDifference ADD CONSTRAINT fk_ccvd_sourcecategory FOREIGN KEY (p_sourcecategory_pk) REFERENCES Categories(pk);
ALTER TABLE CategoryCatalogVersionDifference ADD CONSTRAINT fk_ccvd_targetcategory FOREIGN KEY (p_targetcategory_pk) REFERENCES Categories(pk);
ALTER TABLE CategoryCatalogVersionDifference ADD CONSTRAINT fk_ccvd_mode FOREIGN KEY (p_mode) REFERENCES CategoryDifferenceMode(code);

-- PreviewTickets
ALTER TABLE PreviewTickets ADD CONSTRAINT fk_previewtickets_previewcatalogversion FOREIGN KEY (p_previewcatalogversion_pk) REFERENCES CatalogVersions(pk);
-- external/core-platform type (User), table assumed to exist elsewhere:
ALTER TABLE PreviewTickets ADD CONSTRAINT fk_previewtickets_createdby FOREIGN KEY (p_createdby_pk) REFERENCES User(pk);

-- VariantProduct
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE VariantProduct ADD CONSTRAINT fk_variantproduct_baseproduct FOREIGN KEY (p_baseproduct_pk) REFERENCES Products(pk);

-- ItemSyncDescriptor
ALTER TABLE ItemSyncDescriptor ADD CONSTRAINT fk_itemsyncdescriptor_cronjob FOREIGN KEY (p_cronjob_pk) REFERENCES SyncItemCronJob(pk);
-- external/core-platform type (Item), table assumed to exist elsewhere:
ALTER TABLE ItemSyncDescriptor ADD CONSTRAINT fk_itemsyncdescriptor_targetitem FOREIGN KEY (p_targetitem_pk) REFERENCES Item(pk);

-- SyncItemCronJob
ALTER TABLE SyncItemCronJob ADD CONSTRAINT fk_syncitemcronjob_job FOREIGN KEY (p_job_pk) REFERENCES SyncItemJob(pk);

-- SyncItemJob
ALTER TABLE SyncItemJob ADD CONSTRAINT fk_syncitemjob_sourceversion FOREIGN KEY (p_sourceversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE SyncItemJob ADD CONSTRAINT fk_syncitemjob_targetversion FOREIGN KEY (p_targetversion_pk) REFERENCES CatalogVersions(pk);

-- CatalogVersionSyncCronJob
ALTER TABLE CatalogVersionSyncCronJob ADD CONSTRAINT fk_cvscj_activecronjobhistory FOREIGN KEY (p_activecronjobhistory_pk) REFERENCES CVSyncCronJobHistories(pk);

-- CatalogVersionSyncScheduleMedia
ALTER TABLE CatalogVersionSyncScheduleMedia ADD CONSTRAINT fk_cvssm_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE CatalogVersionSyncScheduleMedia ADD CONSTRAINT fk_cvssm_cronjob FOREIGN KEY (p_cronjob_pk) REFERENCES CatalogVersionSyncCronJob(pk);

-- SynAttCfg
ALTER TABLE SynAttCfg ADD CONSTRAINT fk_synattcfg_syncjob FOREIGN KEY (p_syncjob_pk) REFERENCES SyncItemJob(pk);
-- external/core-platform type (AttributeDescriptor), table assumed to exist elsewhere:
ALTER TABLE SynAttCfg ADD CONSTRAINT fk_synattcfg_attributedescriptor FOREIGN KEY (p_attributedescriptor_pk) REFERENCES AttributeDescriptor(pk);

-- ItemSyncTimestamps
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_syncjob FOREIGN KEY (p_syncjob_pk) REFERENCES SyncItemJob(pk);
-- external/core-platform type (Item), table assumed to exist elsewhere:
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_sourceitem FOREIGN KEY (p_sourceitem_pk) REFERENCES Item(pk);
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_targetitem FOREIGN KEY (p_targetitem_pk) REFERENCES Item(pk);
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_sourceversion FOREIGN KEY (p_sourceversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_targetversion FOREIGN KEY (p_targetversion_pk) REFERENCES CatalogVersions(pk);
ALTER TABLE ItemSyncTimestamps ADD CONSTRAINT fk_ist_pendingattributesownerjob FOREIGN KEY (p_pendingattributesownerjob_pk) REFERENCES SyncItemCronJob(pk);

-- ClassificationSystemVersion
ALTER TABLE ClassificationSystemVersion ADD CONSTRAINT fk_csv_catalog FOREIGN KEY (p_catalog_pk) REFERENCES ClassificationSystem(pk);

-- ClassificationClass
ALTER TABLE ClassificationClass ADD CONSTRAINT fk_classificationclass_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES ClassificationSystemVersion(pk);

-- ClassificationKeyword
ALTER TABLE ClassificationKeyword ADD CONSTRAINT fk_classificationkeyword_catalog FOREIGN KEY (p_catalog_pk) REFERENCES ClassificationSystem(pk);
ALTER TABLE ClassificationKeyword ADD CONSTRAINT fk_classificationkeyword_catalogversion FOREIGN KEY (p_catalogversion_pk) REFERENCES ClassificationSystemVersion(pk);

-- ClAttrUnt
ALTER TABLE ClAttrUnt ADD CONSTRAINT fk_clattrunt_systemversion FOREIGN KEY (p_systemversion_pk) REFERENCES ClassificationSystemVersion(pk);
ALTER TABLE ClAttrUntLp ADD CONSTRAINT fk_clattruntlp_item FOREIGN KEY (item_pk) REFERENCES ClAttrUnt(pk);

-- Cat2AttrRel
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_class FOREIGN KEY (p_classificationclass_pk) REFERENCES ClassificationClass(pk);
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_attribute FOREIGN KEY (p_classificationattribute_pk) REFERENCES ClassificationAttrs(pk);
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_systemversion FOREIGN KEY (p_systemversion_pk) REFERENCES ClassificationSystemVersion(pk);
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_unit FOREIGN KEY (p_unit_pk) REFERENCES ClAttrUnt(pk);
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_attributetype FOREIGN KEY (p_attributetype) REFERENCES ClassificationAttributeTypeEnum(code);
-- external/core-platform type (ComposedType), table assumed to exist elsewhere:
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_referencetype FOREIGN KEY (p_referencetype_pk) REFERENCES ComposedType(pk);
ALTER TABLE Cat2AttrRel ADD CONSTRAINT fk_cat2attrrel_visibility FOREIGN KEY (p_visibility) REFERENCES ClassificationAttributeVisibilityEnum(code);
ALTER TABLE Cat2AttrRelLp ADD CONSTRAINT fk_cat2attrrellp_item FOREIGN KEY (item_pk) REFERENCES Cat2AttrRel(pk);

-- ClassificationAttrs
ALTER TABLE ClassificationAttrs ADD CONSTRAINT fk_classificationattrs_systemversion FOREIGN KEY (p_systemversion_pk) REFERENCES ClassificationSystemVersion(pk);
ALTER TABLE ClassificationAttrsLp ADD CONSTRAINT fk_classificationattrslp_item FOREIGN KEY (item_pk) REFERENCES ClassificationAttrs(pk);

-- ClassAttrValues
ALTER TABLE ClassAttrValues ADD CONSTRAINT fk_classattrvalues_systemversion FOREIGN KEY (p_systemversion_pk) REFERENCES ClassificationSystemVersion(pk);
ALTER TABLE ClassAttrValuesLp ADD CONSTRAINT fk_classattrvalueslp_item FOREIGN KEY (item_pk) REFERENCES ClassAttrValues(pk);

-- Attr2ValueRel
ALTER TABLE Attr2ValueRel ADD CONSTRAINT fk_attr2valuerel_value FOREIGN KEY (p_value_pk) REFERENCES ClassAttrValues(pk);
ALTER TABLE Attr2ValueRel ADD CONSTRAINT fk_attr2valuerel_attributeassignment FOREIGN KEY (p_attributeassignment_pk) REFERENCES Cat2AttrRel(pk);
ALTER TABLE Attr2ValueRel ADD CONSTRAINT fk_attr2valuerel_attribute FOREIGN KEY (p_attribute_pk) REFERENCES ClassificationAttrs(pk);
ALTER TABLE Attr2ValueRel ADD CONSTRAINT fk_attr2valuerel_systemversion FOREIGN KEY (p_systemversion_pk) REFERENCES ClassificationSystemVersion(pk);

-- ProductFeatures
ALTER TABLE ProductFeatures ADD CONSTRAINT fk_productfeatures_classattrassignment FOREIGN KEY (p_classificationattributeassignment_pk) REFERENCES Cat2AttrRel(pk);
-- external/core-platform type (Language), table assumed to exist elsewhere:
ALTER TABLE ProductFeatures ADD CONSTRAINT fk_productfeatures_language FOREIGN KEY (p_language_pk) REFERENCES Language(pk);
ALTER TABLE ProductFeatures ADD CONSTRAINT fk_productfeatures_unit FOREIGN KEY (p_unit_pk) REFERENCES ClAttrUnt(pk);
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE ProductFeatures ADD CONSTRAINT fk_productfeatures_product FOREIGN KEY (p_product_pk) REFERENCES Products(pk);

-- Relation link tables (section 3)
ALTER TABLE Prod2KeywordRel ADD CONSTRAINT fk_prod2keywordrel_source FOREIGN KEY (source_pk) REFERENCES Keywords(pk);
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE Prod2KeywordRel ADD CONSTRAINT fk_prod2keywordrel_target FOREIGN KEY (target_pk) REFERENCES Products(pk);

ALTER TABLE Cat2KeywordRel ADD CONSTRAINT fk_cat2keywordrel_source FOREIGN KEY (source_pk) REFERENCES Categories(pk);
ALTER TABLE Cat2KeywordRel ADD CONSTRAINT fk_cat2keywordrel_target FOREIGN KEY (target_pk) REFERENCES Keywords(pk);

ALTER TABLE Cat2PrincRel ADD CONSTRAINT fk_cat2princrel_source FOREIGN KEY (source_pk) REFERENCES Categories(pk);
-- external/core-platform type (Principal), table assumed to exist elsewhere:
ALTER TABLE Cat2PrincRel ADD CONSTRAINT fk_cat2princrel_target FOREIGN KEY (target_pk) REFERENCES Principal(pk);

-- external/core-platform type (Principal), table assumed to exist elsewhere:
ALTER TABLE Pcp2WrtbleCVRel ADD CONSTRAINT fk_pcp2wrtblecvrel_source FOREIGN KEY (source_pk) REFERENCES Principal(pk);
ALTER TABLE Pcp2WrtbleCVRel ADD CONSTRAINT fk_pcp2wrtblecvrel_target FOREIGN KEY (target_pk) REFERENCES CatalogVersions(pk);

-- external/core-platform type (Principal), table assumed to exist elsewhere:
ALTER TABLE Pcpl2RdbleCVRel ADD CONSTRAINT fk_pcpl2rdblecvrel_source FOREIGN KEY (source_pk) REFERENCES Principal(pk);
ALTER TABLE Pcpl2RdbleCVRel ADD CONSTRAINT fk_pcpl2rdblecvrel_target FOREIGN KEY (target_pk) REFERENCES CatalogVersions(pk);

ALTER TABLE SyncJob2TypeRel ADD CONSTRAINT fk_syncjob2typerel_source FOREIGN KEY (source_pk) REFERENCES SyncItemJob(pk);
-- external/core-platform type (ComposedType), table assumed to exist elsewhere:
ALTER TABLE SyncJob2TypeRel ADD CONSTRAINT fk_syncjob2typerel_target FOREIGN KEY (target_pk) REFERENCES ComposedType(pk);

ALTER TABLE SyncJob2LangRel ADD CONSTRAINT fk_syncjob2langrel_source FOREIGN KEY (source_pk) REFERENCES SyncItemJob(pk);
-- external/core-platform type (Language), table assumed to exist elsewhere:
ALTER TABLE SyncJob2LangRel ADD CONSTRAINT fk_syncjob2langrel_target FOREIGN KEY (target_pk) REFERENCES Language(pk);

ALTER TABLE SyncJob2PcplRel ADD CONSTRAINT fk_syncjob2pcplrel_source FOREIGN KEY (source_pk) REFERENCES SyncItemJob(pk);
-- external/core-platform type (Principal), table assumed to exist elsewhere:
ALTER TABLE SyncJob2PcplRel ADD CONSTRAINT fk_syncjob2pcplrel_target FOREIGN KEY (target_pk) REFERENCES Principal(pk);

ALTER TABLE Cat2ProdRel ADD CONSTRAINT fk_cat2prodrel_source FOREIGN KEY (source_pk) REFERENCES Categories(pk);
-- external/core-platform type (Product), table assumed to exist elsewhere:
ALTER TABLE Cat2ProdRel ADD CONSTRAINT fk_cat2prodrel_target FOREIGN KEY (target_pk) REFERENCES Products(pk);

ALTER TABLE Cat2CatRel ADD CONSTRAINT fk_cat2catrel_source FOREIGN KEY (source_pk) REFERENCES Categories(pk);
ALTER TABLE Cat2CatRel ADD CONSTRAINT fk_cat2catrel_target FOREIGN KEY (target_pk) REFERENCES Categories(pk);

ALTER TABLE Cat2MedRel ADD CONSTRAINT fk_cat2medrel_source FOREIGN KEY (source_pk) REFERENCES Categories(pk);
-- external/core-platform type (Media), table assumed to exist elsewhere:
ALTER TABLE Cat2MedRel ADD CONSTRAINT fk_cat2medrel_target FOREIGN KEY (target_pk) REFERENCES Media(pk);

ALTER TABLE CatalogVersionSyncJob_LinkRel ADD CONSTRAINT fk_cvsjlinkrel_source FOREIGN KEY (source_pk) REFERENCES CatalogVersionSyncJob(pk);
ALTER TABLE CatalogVersionSyncJob_LinkRel ADD CONSTRAINT fk_cvsjlinkrel_target FOREIGN KEY (target_pk) REFERENCES CatalogVersionSyncJob(pk);

-- ============================================================================
-- END OF FILE
-- ============================================================================
