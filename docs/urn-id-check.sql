-- =====================================================================================================
-- docs/urn-id-check.sql – Prüfung vor dem Upgrade auf common-util 3.13.0 (MoMaSoft-115)
--
-- WOFÜR: Ab 3.13.0 ist AbstractEntity.id ein echtes Urn-Attribut (Hibernate-JavaType). Jeder Wert der
--        Spalte "id" wird beim Laden mit Urn.parse gelesen und beim Schreiben mit toUrnString erzeugt.
--        Diese Prüfung findet IDs, die dabei NICHT identisch zurückkommen.
--
-- NUR SELECT: Das Skript ändert nichts. Es erzeugt je Tabelle ein SELECT und führt es per psql \gexec aus.
--
-- AUSFÜHREN: je Datenbank eines Dienstes (betrifft jede Tabelle mit Entity auf AbstractEntity-Basis).
--            Geprüft werden automatisch, NUR im Schema public, alle VARCHAR/TEXT-Spalten
--              (a) "id" und
--              (b) Fremdschlüssel-Spalten, die per FK-Constraint auf eine Spalte "id" zeigen
--                  (@ManyToOne-Join-Spalten wie product_id – auch sie werden jetzt über UrnJavaType gelesen).
--            Liegen Entities in einem anderen Schema, unten 'public' anpassen.
--            Tabellen fremder Bibliotheken (Liquibase, ShedLock, Spring Session, Quartz, Flyway) sind
--            ausgenommen; weitere solche Tabellen können falsche INVALID-Treffer liefern -> Liste ergänzen.
--            Aufruf:  psql -h <host> -U <user> -d <db> -f docs/urn-id-check.sql
--            Leere Ergebnisse (nur Kopfzeilen) = alles in Ordnung.
--
-- TREFFER VOR DEM UPGRADE BEREINIGEN:
--   INVALID        -> keine gültige URN: das Laden der Entity scheitert nach dem Upgrade mit einem Fehler.
--   NOT_CANONICAL  -> wird anders zurückgeschrieben (Spalte parsed_as): UPDATE/DELETE per WHERE id = ?
--                     treffen die Zeile nicht mehr (OptimisticLockException).
--   Bereinigen heißt: ID (und alle Fremdschlüssel darauf) auf parsed_as bzw. eine gültige URN umstellen.
-- =====================================================================================================
-- Nachbau von Urn.parse:
--   Segmente = id an ':' getrennt, leere/nur-Leerzeichen-Segmente entfallen (isNotBlank).
--   Gültig, wenn >= 3 Segmente und das erste exakt 'urn' ist.
--   3 Segmente  -> urn:<ns>:<nss>
--   >=4         -> urn:<ns>:<snid...>:<nss>, snids als Set (Duplikate fallen weg, erste Reihenfolge bleibt)
--

\pset footer off

SELECT format($q$
SELECT %1$L AS table_name, %2$L AS column_name, c.raw_id, c.problem, c.parsed_as
FROM (
  SELECT t.raw_id,
         CASE WHEN p.parts IS NULL OR cardinality(p.parts) < 3 OR p.parts[1] <> 'urn' THEN 'INVALID'
              ELSE 'NOT_CANONICAL' END AS problem,
         CASE WHEN p.parts IS NULL OR cardinality(p.parts) < 3 OR p.parts[1] <> 'urn' THEN NULL
              WHEN cardinality(p.parts) = 3 THEN 'urn:' || p.parts[2] || ':' || p.parts[3]
              ELSE 'urn:' || p.parts[2] || ':' ||
                   (SELECT string_agg(s.seg, ':' ORDER BY s.first_pos)
                      FROM (SELECT x.seg, min(x.pos) AS first_pos
                              FROM unnest(p.parts[3:cardinality(p.parts) - 1]) WITH ORDINALITY AS x(seg, pos)
                             GROUP BY x.seg) s)
                   || ':' || p.parts[cardinality(p.parts)]
         END AS parsed_as
  FROM (SELECT %2$I::text AS raw_id FROM %3$I.%1$I WHERE %2$I IS NOT NULL) t
  CROSS JOIN LATERAL (
    SELECT array_agg(u.seg ORDER BY u.pos) AS parts
      FROM unnest(string_to_array(t.raw_id, ':')) WITH ORDINALITY AS u(seg, pos)
     WHERE u.seg !~ '^\s*$'
  ) p
) c
WHERE c.parsed_as IS DISTINCT FROM c.raw_id
ORDER BY c.raw_id
$q$, col.table_name, col.column_name, col.table_schema)
FROM (
  -- (a) Primärschlüssel-Spalten "id"
  SELECT c.table_schema, c.table_name, c.column_name
    FROM information_schema.columns c
   WHERE c.column_name = 'id'
  UNION
  -- (b) Fremdschlüssel-Spalten, die auf eine Spalte "id" zeigen (@ManyToOne/@JoinColumn, z. B. product_id)
  SELECT ns.nspname, cl.relname, att.attname
    FROM pg_constraint con
    JOIN pg_class cl      ON cl.oid = con.conrelid
    JOIN pg_namespace ns  ON ns.oid = cl.relnamespace
    JOIN LATERAL unnest(con.conkey, con.confkey) AS k(src, dst) ON true
    JOIN pg_attribute att ON att.attrelid = con.conrelid AND att.attnum = k.src
    JOIN pg_attribute ref ON ref.attrelid = con.confrelid AND ref.attnum = k.dst
   WHERE con.contype = 'f' AND ref.attname = 'id'
) col
JOIN information_schema.columns typ
  ON typ.table_schema = col.table_schema AND typ.table_name = col.table_name AND typ.column_name = col.column_name
JOIN information_schema.tables tab
  ON tab.table_schema = col.table_schema AND tab.table_name = col.table_name AND tab.table_type = 'BASE TABLE'
WHERE col.table_schema = 'public'
  AND typ.data_type IN ('character varying', 'text')
  -- Tabellen fremder Bibliotheken (keine URN-IDs) ausnehmen; bei Bedarf ergänzen:
  AND col.table_name NOT LIKE 'databasechangelog%'
  AND col.table_name NOT IN ('shedlock', 'flyway_schema_history')
  AND col.table_name NOT LIKE 'spring_session%'
  AND col.table_name NOT LIKE 'qrtz\_%'
ORDER BY col.table_name, col.column_name
\gexec

-- Weitere Spalten ohne FK-Constraint, die Urns speichern (UrnStringConverter, z. B. user_id, created_by),
-- werden nicht automatisch geprüft. Bei Bedarf in Teil (a) z. B.
--   WHERE c.column_name IN ('id', 'user_id', 'created_by', 'last_modified_by')
-- eintragen. Hinweis: Diese Converter-Spalten liefern bei ungültigen Werten weiterhin null statt eines Fehlers.
-- Getestet gegen PostgreSQL 17 mit: 'foo', 'urn:ns', 'URN:ns:nss' (INVALID); 'urn::ns:nss', 'urn:ns: :nss',
-- 'urn:ns:nss:', 'urn:ns:s1:s1:nss', 'urn:ns:a:b:a:nss' (NOT_CANONICAL); 'urn:ns:nss', 'urn:ns:s1:s2:nss' (ok);
-- FK-Spalte child.item_id -> item.id mit 'urn:ns:x:x:nss' (NOT_CANONICAL); shedlock.id 'lock' (ausgenommen).
