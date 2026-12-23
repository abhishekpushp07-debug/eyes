# ADR-0003 · One player, many titles

Accepted 2026-12-23

## Context

A new story should require content work without forking the Android application.

## Decision

One Studio app hosts many titles. Each title is a folder of data compiled to
packs. Engine code never names a title. New mechanics plug into the app,
surface or renderer registry. Scripts select capabilities by typed identifiers.

## Consequences

Genericity checks guard the boundary. The player receives compiled content.
Author notes, original scripts and compilation tools stay out of the APK.

## Reversal

A title-specific player would change a law. Record the alternative, stop for
owner approval, then test compatibility with existing packs and saves.
