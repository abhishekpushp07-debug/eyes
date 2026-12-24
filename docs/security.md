# Secrets and signing

Never commit a keystore, password, API key, private key or service-account file. Git ignores
local.properties, keystores including *.jks, private keys and local environment files. Keep
sensitive files outside the checkout even when an ignore pattern applies.

Debug and benchmark builds use the default Android debug keystore. Release signing material
belongs only on the owner's machine and in CI secrets. The build reads STUDIO_KEYSTORE,
STUDIO_KEYSTORE_PASSWORD, STUDIO_KEY_ALIAS and STUDIO_KEY_PASSWORD from its environment.
STUDIO_KEYSTORE points to a temporary or local file outside the repository.

Book 1 has no networking or API keys. Run ./gradlew checkSecrets before committing. The gate
runs the same scan over tracked and non-ignored new files. A finding shows the path and line
only. Remove the credential and rotate it immediately if it was exposed.
