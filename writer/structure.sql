--
-- PostgreSQL database dump
--

-- Dumped from database version 16.0
-- Dumped by pg_dump version 16.0

SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

--
-- Name: public; Type: SCHEMA; Schema: -; Owner: -
--

CREATE SCHEMA public;


--
-- Name: SCHEMA public; Type: COMMENT; Schema: -; Owner: -
--

COMMENT ON SCHEMA public IS 'standard public schema';


SET default_tablespace = '';

--
-- Name: source_actions; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.source_actions (
    id character varying(255) NOT NULL,
    tenant_id bigint NOT NULL
)
PARTITION BY HASH (tenant_id);


SET default_table_access_method = heap;

--
-- Name: source_actions_p000; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.source_actions_p000 (
    id character varying(255) NOT NULL,
    tenant_id bigint NOT NULL
);


--
-- Name: source_actions_p001; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.source_actions_p001 (
    id character varying(255) NOT NULL,
    tenant_id bigint NOT NULL
);


--
-- Name: flyway_schema_history; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.flyway_schema_history (
    installed_rank integer NOT NULL,
    version character varying(50),
    description character varying(200) NOT NULL,
    type character varying(20) NOT NULL,
    script character varying(1000) NOT NULL,
    checksum integer,
    installed_by character varying(100) NOT NULL,
    installed_on timestamp without time zone DEFAULT now() NOT NULL,
    execution_time integer NOT NULL,
    success boolean NOT NULL
);


--
-- Name: recent_activities; Type: TABLE; Schema: public; Owner: -
--

CREATE TABLE public.recent_activities (
    tenant_id bigint NOT NULL,
    person_id bigint NOT NULL,
    action character varying(255) NOT NULL,
    occurred_at timestamp without time zone NOT NULL
);


--
-- Name: source_actions_p000; Type: TABLE ATTACH; Schema: public; Owner: -
--

ALTER TABLE ONLY public.source_actions ATTACH PARTITION public.source_actions_p000 FOR VALUES WITH (modulus 2, remainder 0);


--
-- Name: source_actions_p001; Type: TABLE ATTACH; Schema: public; Owner: -
--

ALTER TABLE ONLY public.source_actions ATTACH PARTITION public.source_actions_p001 FOR VALUES WITH (modulus 2, remainder 1);


--
-- Name: source_actions source_actions_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.source_actions
    ADD CONSTRAINT source_actions_pkey PRIMARY KEY (tenant_id, id);


--
-- Name: source_actions_p000 source_actions_p000_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.source_actions_p000
    ADD CONSTRAINT source_actions_p000_pkey PRIMARY KEY (tenant_id, id);


--
-- Name: source_actions_p001 source_actions_p001_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.source_actions_p001
    ADD CONSTRAINT source_actions_p001_pkey PRIMARY KEY (tenant_id, id);


--
-- Name: flyway_schema_history flyway_schema_history_pk; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.flyway_schema_history
    ADD CONSTRAINT flyway_schema_history_pk PRIMARY KEY (installed_rank);


--
-- Name: recent_activities recent_activities_pkey; Type: CONSTRAINT; Schema: public; Owner: -
--

ALTER TABLE ONLY public.recent_activities
    ADD CONSTRAINT recent_activities_pkey PRIMARY KEY (occurred_at, tenant_id, person_id, action);


--
-- Name: flyway_schema_history_s_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX flyway_schema_history_s_idx ON public.flyway_schema_history USING btree (success);


--
-- Name: recent_activities_tenant_id_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX recent_activities_tenant_id_idx ON public.recent_activities USING btree (tenant_id);


--
-- Name: recent_activities_person_id_idx; Type: INDEX; Schema: public; Owner: -
--

CREATE INDEX recent_activities_person_id_idx ON public.recent_activities USING btree (person_id);


--
-- Name: source_actions_p000_pkey; Type: INDEX ATTACH; Schema: public; Owner: -
--

ALTER INDEX public.source_actions_pkey ATTACH PARTITION public.source_actions_p000_pkey;


--
-- Name: source_actions_p001_pkey; Type: INDEX ATTACH; Schema: public; Owner: -
--

ALTER INDEX public.source_actions_pkey ATTACH PARTITION public.source_actions_p001_pkey;


--
-- PostgreSQL database dump complete
--

