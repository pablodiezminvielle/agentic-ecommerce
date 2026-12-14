CREATE TABLE orders (
    id uuid PRIMARY KEY,
    customer_id varchar(100) NOT NULL,
    status varchar(20) NOT NULL CHECK (status = 'CREATED'),
    currency char(3) NOT NULL,
    total numeric(19,3) NOT NULL CHECK (total >= 0),
    created_at timestamptz NOT NULL
);

CREATE TABLE order_lines (
    order_id uuid NOT NULL REFERENCES orders (id),
    line_number integer NOT NULL CHECK (line_number > 0),
    sku varchar(64) NOT NULL,
    quantity integer NOT NULL CHECK (quantity BETWEEN 1 AND 10000),
    unit_price numeric(19,3) NOT NULL CHECK (unit_price >= 0),
    line_total numeric(19,3) NOT NULL CHECK (line_total >= 0),
    PRIMARY KEY (order_id, line_number)
);
