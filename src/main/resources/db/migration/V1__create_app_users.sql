create table app_users (
    id uuid primary key,
    email varchar(255) not null unique,
    display_name varchar(120) not null,
    password_hash varchar(255) not null,
    role varchar(40) not null,
    created_at timestamp with time zone not null,
    updated_at timestamp with time zone not null
);
