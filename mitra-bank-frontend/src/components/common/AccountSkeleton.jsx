// ==========================================
// MITRA BANK - ACCOUNT LOADING SKELETON
// ==========================================

export default function AccountSkeleton() {

    return (

        <div
            className="row g-3 mt-3"
            role="status"
            aria-label="Loading bank accounts"
        >

            {[1, 2, 3].map(item => (

                <div
                    className="col-md-4"
                    key={item}
                >

                    <div className="account-card placeholder-glow">

                        {/* Account status */}

                        <span className="placeholder col-4 mb-3" />

                        {/* Account type */}

                        <span className="placeholder col-8 mb-3" />

                        {/* Account number */}

                        <span className="placeholder col-6 mb-3" />

                        {/* Account balance */}

                        <span className="placeholder col-12 mb-3" />

                        {/* Transfer button */}

                        <span className="placeholder col-12" />

                    </div>

                </div>

            ))}

        </div>

    );

}