--
-- PostgreSQL database dump
--

\restrict ncgyFz0CQSuJVZx923DZ4mHmhHuyG0drf6j5RMZp62rgQJAIcdPkiF4bWxZl1LM

-- Dumped from database version 18.6
-- Dumped by pg_dump version 18.6

-- Started on 2026-11-12 13:04:28

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- TOC entry 6 (class 2615 OID 16398)
-- Name: aqualoop; Type: SCHEMA; Schema: -; Owner: postgres
--

CREATE SCHEMA aqualoop;


ALTER SCHEMA aqualoop OWNER TO postgres;

SET default_tablespace = '';

SET default_table_access_method = heap;

--
-- TOC entry 226 (class 1259 OID 16484)
-- Name: container_returns; Type: TABLE; Schema: aqualoop; Owner: postgres
--

CREATE TABLE aqualoop.container_returns (
    return_id bigint NOT NULL,
    household_id character varying(3) NOT NULL,
    order_id bigint,
    container_type text DEFAULT '20L_container'::text NOT NULL,
    quantity integer NOT NULL,
    damaged_quantity integer DEFAULT 0 NOT NULL,
    returned_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT container_returns_check CHECK (((damaged_quantity >= 0) AND (damaged_quantity <= quantity))),
    CONSTRAINT container_returns_quantity_check CHECK ((quantity > 0))
);


ALTER TABLE aqualoop.container_returns OWNER TO postgres;

--
-- TOC entry 225 (class 1259 OID 16483)
-- Name: container_returns_return_id_seq; Type: SEQUENCE; Schema: aqualoop; Owner: postgres
--

ALTER TABLE aqualoop.container_returns ALTER COLUMN return_id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME aqualoop.container_returns_return_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 222 (class 1259 OID 16430)
-- Name: delivery_runs; Type: TABLE; Schema: aqualoop; Owner: postgres
--

CREATE TABLE aqualoop.delivery_runs (
    run_id bigint NOT NULL,
    delivery_date date NOT NULL,
    run text NOT NULL,
    status text DEFAULT 'scheduled'::text NOT NULL,
    CONSTRAINT delivery_runs_run_check CHECK ((run = ANY (ARRAY['morning'::text, 'afternoon'::text]))),
    CONSTRAINT delivery_runs_status_check CHECK ((status = ANY (ARRAY['scheduled'::text, 'in_progress'::text, 'completed'::text, 'cancelled'::text])))
);


ALTER TABLE aqualoop.delivery_runs OWNER TO postgres;

--
-- TOC entry 221 (class 1259 OID 16429)
-- Name: delivery_runs_run_id_seq; Type: SEQUENCE; Schema: aqualoop; Owner: postgres
--

ALTER TABLE aqualoop.delivery_runs ALTER COLUMN run_id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME aqualoop.delivery_runs_run_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 220 (class 1259 OID 16399)
-- Name: households; Type: TABLE; Schema: aqualoop; Owner: postgres
--

CREATE TABLE aqualoop.households (
    household_id character varying(3) NOT NULL,
    label text NOT NULL,
    contact_name text NOT NULL,
    phone text,
    area text NOT NULL,
    address text NOT NULL,
    usual_delivery_day smallint NOT NULL,
    usual_run text NOT NULL,
    standing_order jsonb DEFAULT '[]'::jsonb NOT NULL,
    frequency text DEFAULT 'weekly'::text NOT NULL,
    reminders_opt_in boolean DEFAULT false NOT NULL,
    active boolean DEFAULT true NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT households_area_check CHECK ((area = ANY (ARRAY['North'::text, 'South'::text, 'East'::text, 'West'::text]))),
    CONSTRAINT households_frequency_check CHECK ((frequency = ANY (ARRAY['weekly'::text, 'fortnightly'::text]))),
    CONSTRAINT households_usual_delivery_day_check CHECK (((usual_delivery_day >= 0) AND (usual_delivery_day <= 6))),
    CONSTRAINT households_usual_run_check CHECK ((usual_run = ANY (ARRAY['morning'::text, 'afternoon'::text])))
);


ALTER TABLE aqualoop.households OWNER TO postgres;

--
-- TOC entry 224 (class 1259 OID 16447)
-- Name: orders; Type: TABLE; Schema: aqualoop; Owner: postgres
--

CREATE TABLE aqualoop.orders (
    order_id bigint NOT NULL,
    household_id character varying(3),
    run_id bigint,
    delivery_date date,
    run text,
    intent text NOT NULL,
    quantity integer,
    returns_requested integer DEFAULT 0 NOT NULL,
    source text,
    status text DEFAULT 'owner_review'::text NOT NULL,
    message_text text,
    confidence numeric(4,3),
    review_reasons text[] DEFAULT ARRAY[]::text[] NOT NULL,
    received_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT orders_confidence_check CHECK (((confidence >= (0)::numeric) AND (confidence <= (1)::numeric))),
    CONSTRAINT orders_intent_check CHECK ((intent = ANY (ARRAY['new'::text, 'change'::text, 'skip'::text, 'cancel'::text, 'return_only'::text, 'query'::text, 'complaint'::text, 'opt_out'::text, 'unclear'::text]))),
    CONSTRAINT orders_quantity_check CHECK ((quantity >= 0)),
    CONSTRAINT orders_returns_requested_check CHECK ((returns_requested >= 0)),
    CONSTRAINT orders_run_check CHECK ((run = ANY (ARRAY['morning'::text, 'afternoon'::text]))),
    CONSTRAINT orders_source_check CHECK ((source = ANY (ARRAY['standing'::text, 'one_off'::text, 'pickup_only'::text]))),
    CONSTRAINT orders_status_check CHECK ((status = ANY (ARRAY['owner_review'::text, 'confirmed'::text, 'rejected'::text, 'cancelled'::text])))
);


ALTER TABLE aqualoop.orders OWNER TO postgres;

--
-- TOC entry 223 (class 1259 OID 16446)
-- Name: orders_order_id_seq; Type: SEQUENCE; Schema: aqualoop; Owner: postgres
--

ALTER TABLE aqualoop.orders ALTER COLUMN order_id ADD GENERATED ALWAYS AS IDENTITY (
    SEQUENCE NAME aqualoop.orders_order_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1
);


--
-- TOC entry 4812 (class 2606 OID 16501)
-- Name: container_returns container_returns_pkey; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.container_returns
    ADD CONSTRAINT container_returns_pkey PRIMARY KEY (return_id);


--
-- TOC entry 4804 (class 2606 OID 16445)
-- Name: delivery_runs delivery_runs_delivery_date_run_key; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.delivery_runs
    ADD CONSTRAINT delivery_runs_delivery_date_run_key UNIQUE (delivery_date, run);


--
-- TOC entry 4806 (class 2606 OID 16443)
-- Name: delivery_runs delivery_runs_pkey; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.delivery_runs
    ADD CONSTRAINT delivery_runs_pkey PRIMARY KEY (run_id);


--
-- TOC entry 4800 (class 2606 OID 16428)
-- Name: households households_phone_key; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.households
    ADD CONSTRAINT households_phone_key UNIQUE (phone);


--
-- TOC entry 4802 (class 2606 OID 16426)
-- Name: households households_pkey; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.households
    ADD CONSTRAINT households_pkey PRIMARY KEY (household_id);


--
-- TOC entry 4810 (class 2606 OID 16472)
-- Name: orders orders_pkey; Type: CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.orders
    ADD CONSTRAINT orders_pkey PRIMARY KEY (order_id);


--
-- TOC entry 4807 (class 1259 OID 16512)
-- Name: idx_aqualoop_orders_delivery; Type: INDEX; Schema: aqualoop; Owner: postgres
--

CREATE INDEX idx_aqualoop_orders_delivery ON aqualoop.orders USING btree (delivery_date, run, status);


--
-- TOC entry 4808 (class 1259 OID 16513)
-- Name: idx_aqualoop_orders_household; Type: INDEX; Schema: aqualoop; Owner: postgres
--

CREATE INDEX idx_aqualoop_orders_household ON aqualoop.orders USING btree (household_id, received_at);


--
-- TOC entry 4815 (class 2606 OID 16502)
-- Name: container_returns container_returns_household_id_fkey; Type: FK CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.container_returns
    ADD CONSTRAINT container_returns_household_id_fkey FOREIGN KEY (household_id) REFERENCES aqualoop.households(household_id);


--
-- TOC entry 4816 (class 2606 OID 16507)
-- Name: container_returns container_returns_order_id_fkey; Type: FK CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.container_returns
    ADD CONSTRAINT container_returns_order_id_fkey FOREIGN KEY (order_id) REFERENCES aqualoop.orders(order_id);


--
-- TOC entry 4813 (class 2606 OID 16473)
-- Name: orders orders_household_id_fkey; Type: FK CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.orders
    ADD CONSTRAINT orders_household_id_fkey FOREIGN KEY (household_id) REFERENCES aqualoop.households(household_id);


--
-- TOC entry 4814 (class 2606 OID 16478)
-- Name: orders orders_run_id_fkey; Type: FK CONSTRAINT; Schema: aqualoop; Owner: postgres
--

ALTER TABLE ONLY aqualoop.orders
    ADD CONSTRAINT orders_run_id_fkey FOREIGN KEY (run_id) REFERENCES aqualoop.delivery_runs(run_id);


--
-- TOC entry 4969 (class 0 OID 0)
-- Dependencies: 6
-- Name: SCHEMA aqualoop; Type: ACL; Schema: -; Owner: postgres
--

GRANT USAGE ON SCHEMA aqualoop TO aqualoop_app;


--
-- TOC entry 4970 (class 0 OID 0)
-- Dependencies: 226
-- Name: TABLE container_returns; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,INSERT,DELETE,UPDATE ON TABLE aqualoop.container_returns TO aqualoop_app;


--
-- TOC entry 4971 (class 0 OID 0)
-- Dependencies: 225
-- Name: SEQUENCE container_returns_return_id_seq; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,USAGE ON SEQUENCE aqualoop.container_returns_return_id_seq TO aqualoop_app;


--
-- TOC entry 4972 (class 0 OID 0)
-- Dependencies: 222
-- Name: TABLE delivery_runs; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,INSERT,DELETE,UPDATE ON TABLE aqualoop.delivery_runs TO aqualoop_app;


--
-- TOC entry 4973 (class 0 OID 0)
-- Dependencies: 221
-- Name: SEQUENCE delivery_runs_run_id_seq; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,USAGE ON SEQUENCE aqualoop.delivery_runs_run_id_seq TO aqualoop_app;


--
-- TOC entry 4974 (class 0 OID 0)
-- Dependencies: 220
-- Name: TABLE households; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,INSERT,DELETE,UPDATE ON TABLE aqualoop.households TO aqualoop_app;


--
-- TOC entry 4975 (class 0 OID 0)
-- Dependencies: 224
-- Name: TABLE orders; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,INSERT,DELETE,UPDATE ON TABLE aqualoop.orders TO aqualoop_app;


--
-- TOC entry 4976 (class 0 OID 0)
-- Dependencies: 223
-- Name: SEQUENCE orders_order_id_seq; Type: ACL; Schema: aqualoop; Owner: postgres
--

GRANT SELECT,USAGE ON SEQUENCE aqualoop.orders_order_id_seq TO aqualoop_app;


-- Completed on 2026-11-12 13:04:28

--
-- PostgreSQL database dump complete
--

\unrestrict ncgyFz0CQSuJVZx923DZ4mHmhHuyG0drf6j5RMZp62rgQJAIcdPkiF4bWxZl1LM

