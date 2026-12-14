# Source this file once per disposable demo session. Secrets stay in the shell.
export DB_PASSWORD="$(openssl rand -hex 24)"
export JWT_SECRET="$(openssl rand -base64 32)"
export OPERATOR_PASSWORD="$(openssl rand -hex 12)"
export APPROVER_PASSWORD="$(openssl rand -hex 12)"
export APPROVER2_PASSWORD="$(openssl rand -hex 12)"
export APPROVER3_PASSWORD="$(openssl rand -hex 12)"
