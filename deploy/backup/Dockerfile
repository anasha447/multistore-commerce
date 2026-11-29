# pg_dump of the same major version as the server, age to encrypt, rclone to upload (DEPLOYMENT 7).
FROM postgres:17-alpine@sha256:f9cf3e1f0066f0eb0c48707d864f0ac5941e9ff454a072077d97a4d278d07d73
RUN apk add --no-cache age rclone
# no config file: the bucket comes from RCLONE_CONFIG_BACKUP_* in the settings
ENV TZ=UTC RCLONE_CONFIG=/dev/null
COPY --chmod=755 backup.sh restore.sh /usr/local/bin/
USER postgres
ENTRYPOINT ["backup.sh"]
CMD ["every-hour"]
