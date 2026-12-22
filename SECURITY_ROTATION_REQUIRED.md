# GitTasker credential rotation required

The previous version of `generated-spring/src/main/resources/application.properties` contained live-looking MongoDB and GitHub OAuth credentials. They have been removed from the current application configuration and replaced with environment-variable placeholders.

**Treat the previously committed values as compromised.** Removing them from the latest commit does not remove them from Git history.

Before any public production deployment:

1. Rotate the MongoDB database user's password in MongoDB Atlas, review database access, and update the deployment secret `SPRING_DATA_MONGODB_URI`.
2. Generate a new GitHub OAuth Client Secret in GitHub Developer Settings and update `SPRING_SECURITY_OAUTH2_CLIENT_REGISTRATION_GITHUB_CLIENT_SECRET`. Revoke the old secret.
3. Store both values in Azure Container Apps secrets or a dedicated secret manager. Do not add them to GitHub source files, workflow YAML, frontend assets, or screenshots.
4. Configure the OAuth app's production homepage and callback URLs only after the Azure custom domain is bound:
   - Homepage: `https://gittasker.gritgrid.in`
   - Callback: `https://gittasker.gritgrid.in/login/oauth2/code/github`
5. Review Git history and decide whether to rewrite history to purge the old values. Coordinate any history rewrite with all collaborators first.

For local development, set the variables from `.env.example` in your shell or IDE run configuration. Do not commit actual values.
