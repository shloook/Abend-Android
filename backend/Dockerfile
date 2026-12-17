FROM node:22-alpine

WORKDIR /app
COPY package*.json ./
RUN npm ci --omit=dev
COPY tsconfig.json ./
COPY src ./src
COPY data/prompts ./data/prompts

ENV NODE_ENV=production
ENV PORT=8787
ENV DB_PATH=/data/bandpilot-bff.db

RUN mkdir -p /data
EXPOSE 8787

CMD ["node", "--experimental-strip-types", "src/index.ts"]
