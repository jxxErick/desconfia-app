# pg_dump + rsync for the daily backup (RF45)
FROM postgres:19-alpine
RUN apk add --no-cache rsync
COPY backup.sh /backup.sh
ENTRYPOINT ["/bin/sh", "/backup.sh"]
