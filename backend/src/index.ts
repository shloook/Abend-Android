import { serve } from "@hono/node-server";
import { createBffApp } from "./app.ts";
import { loadConfig } from "./config.ts";
import { BffDatabase } from "./db.ts";

const config = loadConfig();
const db = new BffDatabase(config.dbPath);
const app = createBffApp(config, db);

serve(
  {
    fetch: app.fetch,
    port: config.port,
    hostname: "0.0.0.0"
  },
  (info) => {
    console.info(`BandPilot BFF listening on http://0.0.0.0:${info.port}`);
    console.info(
      `Auth modes: googleOAuth=${Boolean(config.googleClientId && config.googleClientSecret)}, devLocalAuth=${config.allowDevLocalAuth}`
    );
  }
);
