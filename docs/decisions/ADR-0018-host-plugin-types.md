# ADR 0018 — Phone host interfaces

The phone host routes plug-ins with kernel identifiers and compiled script model values. Declare both as direct implementation dependencies in the phone module, where these types define the boundary. The phone still owns no application graph. No new library or transitive artifact is introduced.
