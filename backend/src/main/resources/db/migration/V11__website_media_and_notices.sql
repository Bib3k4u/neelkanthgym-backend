-- V11: website content: who is shown on the public site, the photo gallery, and announcements.
-- Images live on Cloudinary; only their public id and display facts are stored here.

ALTER TABLE staff
    ADD COLUMN show_on_website boolean     NOT NULL DEFAULT false,
    ADD COLUMN website_title   varchar(80),
    ADD COLUMN website_order   integer     NOT NULL DEFAULT 100;

CREATE INDEX ix_staff_website ON staff (website_order, full_name) WHERE show_on_website AND deleted_at IS NULL;

-- A staff photo is one Cloudinary asset; the same asset must never be shared by two people.
CREATE UNIQUE INDEX uq_staff_photo_public_id ON staff (photo_public_id) WHERE photo_public_id IS NOT NULL;

CREATE TABLE gallery_image (
    id          uuid         PRIMARY KEY,
    public_id   varchar(200) NOT NULL,
    width       integer,
    height      integer,
    bytes       bigint,
    format      varchar(10),
    caption     varchar(200),
    alt_text    varchar(200),
    -- null = shown for every branch (managed by the SuperAdmin)
    location_id uuid         REFERENCES location (id),
    position    integer      NOT NULL,
    published   boolean      NOT NULL DEFAULT true,
    created_at  timestamptz  NOT NULL,
    updated_at  timestamptz  NOT NULL,
    created_by  uuid,
    updated_by  uuid,
    version     bigint       NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_gallery_image_public_id ON gallery_image (public_id);
CREATE INDEX ix_gallery_image_order    ON gallery_image (position);
CREATE INDEX ix_gallery_image_location ON gallery_image (location_id);

CREATE TABLE notice (
    id           uuid          PRIMARY KEY,
    -- null = every branch (managed by the SuperAdmin)
    location_id  uuid          REFERENCES location (id),
    title        varchar(120)  NOT NULL,
    body         varchar(1000) NOT NULL,
    kind         varchar(10)   NOT NULL,
    starts_on    date          NOT NULL,
    ends_on      date,
    published    boolean       NOT NULL DEFAULT false,
    published_at timestamptz,
    published_by uuid,
    created_at   timestamptz   NOT NULL,
    updated_at   timestamptz   NOT NULL,
    created_by   uuid,
    updated_by   uuid,
    version      bigint        NOT NULL DEFAULT 0,
    CONSTRAINT ck_notice_kind  CHECK (kind IN ('INFO', 'CLOSURE', 'HOLIDAY', 'OFFER')),
    CONSTRAINT ck_notice_dates CHECK (ends_on IS NULL OR ends_on >= starts_on)
);

CREATE INDEX ix_notice_location ON notice (location_id);
CREATE INDEX ix_notice_live     ON notice (starts_on, ends_on) WHERE published;
