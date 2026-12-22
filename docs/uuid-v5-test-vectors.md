# UUID v5 – Testvektoren (MoMaSoft-116)

Deterministische IDs nach RFC 9562 §5.5: SHA-1 über die 16 Bytes der Namespace-UUID (Big Endian),
gefolgt vom Namen in UTF-8; danach Version 5 und Variante RFC setzen.

Backend: `de.mosimtech.common.core.uuid.Uuids.v5(namespace, name)` bzw.
`UrnBuilder.generateNameBasedID(...)` (URN: `urn:<namespace>[:<snid>...]:<uuid-v5>`).
`java.util.UUID.nameUUIDFromBytes` ist **Version 3** (MD5) und liefert andere Werte.

Jede Implementierung (z. B. die Dart-App) muss diese Vektoren exakt treffen.
Referenz gegengeprüft mit Python `uuid.uuid5`.

## Standard-Namespaces (RFC 9562 §6.6)

| Name | UUID |
| --- | --- |
| DNS | `6ba7b810-9dad-11d1-80b4-00c04fd430c8` |
| URL | `6ba7b811-9dad-11d1-80b4-00c04fd430c8` |
| OID | `6ba7b812-9dad-11d1-80b4-00c04fd430c8` |
| X500 | `6ba7b814-9dad-11d1-80b4-00c04fd430c8` |

## Vektoren

| # | Namespace | Name (UTF-8) | Erwartete UUID | Quelle |
| --- | --- | --- | --- | --- |
| 1 | DNS `6ba7b810-9dad-11d1-80b4-00c04fd430c8` | `www.example.com` | `2ed6657d-e927-568b-95e1-2665a8aea6a2` | RFC 9562 Appendix A.4 |
| 2 | DNS `6ba7b810-9dad-11d1-80b4-00c04fd430c8` | `momasoft.de` | `32a0ff4d-bcee-5f81-a082-98f1862f8461` | eigen |
| 3 | URL `6ba7b811-9dad-11d1-80b4-00c04fd430c8` | `https://momasoft.de/inventory/product/4006381333931` | `def0bd6b-99f3-5d5b-aebb-02ea4d60553e` | eigen |
| 4 | OID `6ba7b812-9dad-11d1-80b4-00c04fd430c8` | `Käse-Brot 🍞` (Nicht-ASCII, prüft UTF-8) | `17fb8a4e-a846-5ef6-b13a-902823823ef2` | eigen |
| 5 | `2ed6657d-e927-568b-95e1-2665a8aea6a2` | *(leerer String)* | `c4b7dd59-976e-561f-9c3b-03d9ac25d290` | eigen |

## URN-Beispiel

`UrnBuilder.generateNameBasedID("momasoft.inventory", Uuids.NAMESPACE_URL,
"https://momasoft.de/inventory/product/4006381333931", "product")`
→ `urn:momasoft.inventory:product:def0bd6b-99f3-5d5b-aebb-02ea4d60553e`
