# Catalogue network audit

The build workflow runs `tools/audit_catalog_network.py` against every built-in package URL and mapped cover URL. The JSON and Markdown reports are uploaded as the `catalogue-network-audit` workflow artifact, including failed endpoints.
