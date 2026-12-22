-- =====================================================================================================
-- docs/urn-id-check.sql – Prüfung vor dem Upgrade auf common-util 3.13.0 (MoMaSoft-115)
--
-- WOFÜR: Ab 3.13.0 ist AbstractEntity.id ein echtes Urn-Attribut (Hibernate-JavaType). Jeder Wert der
--        Spalte "id" wird beim Laden mit Urn.parse gelesen und beim Schreiben mit toUrnString erzeugt.
--        Diese Prüfung findet IDs, die dabei NICHT identisch zurückkommen.
--
-- NUR SELECT: Das Skript ändert nichts. Es erzeugt je Tabelle ein SELECT und führt es per psql \gexec aus.
--
-- AUSFÜHREN: je Datenbank eines Dienstes (betrifft jede Tabelle mit Entity auf AbstractEntity-Basis);
--            das Skript nimmt automatisch alle Tabellen im Schema public mit VARCHAR/TEXT-Spalte "id":
--              psql -h <host> -U <user> -d <db> -f docs/urn-id-check.sql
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
FROM information_schema.columns col
JOIN information_schema.tables tab
  ON tab.table_schema = col.table_schema AND tab.table_name = col.table_name AND tab.table_type = 'BASE TABLE'
WHERE col.table_schema = 'public'
  AND col.column_name = 'id'
  AND col.data_type IN ('character varying', 'text')
  AND col.table_name NOT LIKE 'databasechangelog%'
ORDER BY col.table_name
\gexec

-- Weitere Spalten (z. B. Fremdschlüssel mit UrnStringConverter) prüfen: oben
--   AND col.column_name = 'id'
-- ersetzen durch z. B.
--   AND col.column_name IN ('id', 'user_id', 'created_by', 'last_modified_by')
-- Getestet gegen PostgreSQL 17 mit: 'foo', 'urn:ns', 'URN:ns:nss' (INVALID); 'urn::ns:nss', 'urn:ns: :nss',
-- 'urn:ns:nss:', 'urn:ns:s1:s1:nss', 'urn:ns:a:b:a:nss' (NOT_CANONICAL); 'urn:ns:nss', 'urn:ns:s1:s2:nss' (ok).
